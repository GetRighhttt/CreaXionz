//
//  MicroscopeChecks.swift
//  CreaXionz Verification
//
//  Created by Stefan Bayne on 12/14/26.
//

import ImageIO
import UIKit

/// Checks real UIKit viewport conversion and the production document/export contracts.
/// Gesture routing still requires the physical multi-touch and Mac mouse/trackpad walkthroughs.
@MainActor
enum MicroscopeChecks {
    static func run(output: URL) async throws -> [String] {
        let require = AppleColorChecks.require
        let defaults = UserDefaults(suiteName: "com.stefan.creaxionz.qa.microscope")!
        let model = DrawingEditorViewModel(colorsStore: SavedBrushColorsStore(defaults: defaults))
        let document = CGSize(width: 64, height: 64)
        model.configureDocumentIfNeeded(size: document, scale: 1)
        model.selectPickedColor(UIColor(displayP3Red: 0, green: 1, blue: 0, alpha: 1).cgColor)
        let viewport = DrawingViewportView()
        viewport.frame = CGRect(x: 0, y: 0, width: 320, height: 480)
        let insets = UIEdgeInsets(top: 44, left: 8, bottom: 120, right: 8)
        var requestID = 0
        func configure(_ action: CanvasViewportRequest.Action? = nil, hand: Bool = false) {
            let request = action.map { action in
                requestID += 1
                return CanvasViewportRequest(id: requestID, action: action)
            }
            viewport.configure(
                canvas: model.state.canvas, tool: .brush, documentSize: document,
                isNavigating: hand, obscuredInsets: insets,
                viewportRequest: request, onViewportChange: { _ in },
                onBegin: model.beginStroke, onMove: model.moveStroke,
                onEnd: model.endStroke, onCancel: model.cancelStroke
            )
        }
        configure()
        try require(viewport.currentViewportStatus.isAtFit, "Initial viewport fits the complete document")
        try require(viewport.visibleDocumentRect.contains(CGPoint(x: 0.1, y: 0.1))
            && viewport.visibleDocumentRect.contains(CGPoint(x: 63.9, y: 63.9)), "Fit exposes all document corners")
        guard let scroll = viewport.subviews.first(where: { $0 is UIScrollView }) as? UIScrollView else {
            throw AppleColorChecks.Failure.check("Native scroll viewport")
        }
        try require(scroll.panGestureRecognizer.minimumNumberOfTouches == 2, "Drawing reserves one direct touch")
        configure(hand: true)
        try require(scroll.panGestureRecognizer.minimumNumberOfTouches == 1, "Hand mode enables mouse/single-pointer pan")
        configure(hand: false)
        for _ in 0..<8 { configure(.zoomIn) }
        try require(abs(viewport.currentViewportStatus.magnification - 6) < 0.001, "Zoom is bounded relative to Fit")

        let corners: [(CGPoint, CanvasViewportRequest.Action, CanvasViewportRequest.Action)] = [
            (CGPoint(x: 0.1, y: 0.1), .panLeft, .panUp),
            (CGPoint(x: 63.9, y: 0.1), .panRight, .panUp),
            (CGPoint(x: 63.9, y: 63.9), .panRight, .panDown),
            (CGPoint(x: 0.1, y: 63.9), .panLeft, .panDown)
        ]
        for (corner, horizontal, vertical) in corners {
            for _ in 0..<12 { configure(horizontal); configure(vertical) }
            try require(viewport.visibleDocumentRect.contains(corner), "Zoomed corner reachable: \(corner)")
            let converted = viewport.documentPoint(at: viewport.viewportPoint(for: corner))
            try require(hypot(converted.x - corner.x, converted.y - corner.y) < 0.001, "Native document/viewport conversion round trip")
        }
        try require(model.state.canvas.strokes.isEmpty && !model.state.canUndo, "Navigation creates no drawing history")
        let usableCenter = CGPoint(x: 160, y: 202)
        let centerBeforeResize = viewport.documentPoint(at: usableCenter)
        viewport.frame.size = CGSize(width: 400, height: 560)
        viewport.setNeedsLayout()
        viewport.layoutIfNeeded()
        let centerAfterResize = viewport.documentPoint(at: CGPoint(x: 200, y: 242))
        try require(hypot(centerBeforeResize.x - centerAfterResize.x, centerBeforeResize.y - centerAfterResize.y) < 0.01,
            "Resize preserves the viewed document center")
        try require(abs(viewport.currentViewportStatus.magnification - 6) < 0.001, "Resize preserves relative magnification")
        model.configureDocumentIfNeeded(size: viewport.bounds.size, scale: 2)
        try require(model.state.document?.size == document && model.state.document?.exportScale == 1,
            "Viewport resize never changes export dimensions")

        // Draw using the same native inverse conversion that real pointer events use.
        let point = CGPoint(x: 8, y: 56)
        let sample = viewport.documentPoint(at: viewport.viewportPoint(for: point))
        model.beginStroke(at: sample)
        model.endStroke(at: sample)
        configure()
        let baseline = try await AppleDrawingExportService.png(model.state.canvas, size: document, scale: 1)
        try AppleColorChecks.assertPixel(baseline, expected: [0, 1, 0, 1], x: 8, y: 56, label: "Zoomed drawing exports at document coordinates")
        let origin = viewport.viewportPoint(for: .zero)
        let unit = viewport.viewportPoint(for: CGPoint(x: 1, y: 0))
        let scale = unit.x - origin.x
        guard let image = CanvasViewportRenderer.image(
            canvas: model.state.canvas, previousCanvas: nil, fillProgress: 1,
            documentSize: document, viewportSize: viewport.bounds.size,
            origin: origin, zoom: scale, displayScale: 2
        ) else { throw AppleColorChecks.Failure.check("Visible-region render") }
        try require(image.width == 800 && image.height == 1120,
            "Magnified rendering allocates viewport pixels rather than a 6× document bitmap")
        configure(.fit)
        try require(viewport.currentViewportStatus.isAtFit, "Fit resets the viewport")
        let afterFit = try await AppleDrawingExportService.png(model.state.canvas, size: model.drawingToShare().size, scale: model.drawingToShare().scale)
        try AppleColorChecks.assertPixel(afterFit, expected: [0, 1, 0, 1], x: 8, y: 56, label: "Fit preserves full-document export")
        try require(model.state.canvas.strokes.count == 1, "Fit and resize preserve drawing history")
        try afterFit.write(to: output.appendingPathComponent("microscope-full-document.png"))
        return [
            "PASS: native viewport Fit, bounded zoom, all-corner reach, inverse coordinate conversion",
            "PASS: Hand/two-finger configuration and navigation without history mutations",
            "PASS: resize center/magnification preservation and fixed document/export dimensions",
            "PASS: viewport-sized P3 render and zoomed-drawing/full-document export"
        ]
    }
}
