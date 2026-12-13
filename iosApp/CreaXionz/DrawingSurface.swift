//
//  DrawingSurface.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import SwiftUI
import UIKit

struct DrawingSurface: UIViewRepresentable {
    let canvas: DrawingCanvasState
    let tool: DrawingTool
    let onBegin: (CGPoint) -> Void
    let onMove: ([CGPoint]) -> Void
    let onEnd: (CGPoint) -> Void
    let onCancel: () -> Void

    func makeUIView(context: Context) -> DrawingTouchView {
        DrawingTouchView()
    }

    func updateUIView(_ view: DrawingTouchView, context: Context) {
        view.updateCanvas(canvas)
        view.accessibilityHint = tool == .fill
            ? String(localized: "Double-tap to activate the canvas, then tap to fill the background.")
            : String(localized: "Double-tap to activate the canvas, then tap or drag to draw.")
        view.onBegin = onBegin
        view.onMove = onMove
        view.onEnd = onEnd
        view.onCancel = onCancel
    }
}

final class DrawingTouchView: UIView {
    private var canvas = DrawingCanvasState()
    private var previousCanvas: DrawingCanvasState?
    private var fillStartedAt: CFTimeInterval = 0
    private var fillDisplayLink: CADisplayLink?

    var onBegin: ((CGPoint) -> Void)?
    var onMove: (([CGPoint]) -> Void)?
    var onEnd: ((CGPoint) -> Void)?
    var onCancel: (() -> Void)?

    private var activeTouch: UITouch?
    private var zoom: CGFloat = 1
    private var pinchStartZoom: CGFloat = 1

    func updateCanvas(_ updated: DrawingCanvasState) {
        if updated.fillRevision != canvas.fillRevision {
            fillDisplayLink?.invalidate()
            fillDisplayLink = nil
            previousCanvas = UIAccessibility.isReduceMotionEnabled ? nil : canvas
            if previousCanvas != nil {
                fillStartedAt = CACurrentMediaTime()
                let link = CADisplayLink(target: self, selector: #selector(advanceFill))
                link.add(to: .main, forMode: .common)
                fillDisplayLink = link
            }
        }
        canvas = updated
        setNeedsDisplay()
    }

    @objc private func advanceFill() {
        if CACurrentMediaTime() - fillStartedAt >= BackgroundFillMotion.duration {
            fillDisplayLink?.invalidate()
            fillDisplayLink = nil
            previousCanvas = nil
        }
        setNeedsDisplay()
    }

    init() {
        super.init(frame: .zero)
        isOpaque = true
        contentMode = .redraw
        isAccessibilityElement = true
        accessibilityLabel = String(localized: "Drawing canvas")
        accessibilityTraits.insert(.allowsDirectInteraction)
        accessibilityDirectTouchOptions = .requiresActivation
        accessibilityHint = String(localized: "Double-tap to activate the canvas, then tap or drag to draw.")
        addGestureRecognizer(UIPinchGestureRecognizer(target: self, action: #selector(handlePinch(_:))))
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("Use init() to create the drawing surface.")
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        context.translateBy(x: bounds.midX, y: bounds.midY)
        context.scaleBy(x: zoom, y: zoom)
        context.translateBy(x: -bounds.midX, y: -bounds.midY)
        if let previousCanvas {
            CanvasRenderer.draw(previousCanvas, in: context, bounds: bounds)
            context.saveGState()
            let progress = min(1, CGFloat((CACurrentMediaTime() - fillStartedAt) / BackgroundFillMotion.duration))
            let radius = hypot(bounds.width, bounds.height) * progress
            let origin = canvas.fillOrigin
            context.addEllipse(in: CGRect(x: origin.x - radius, y: origin.y - radius,
                                         width: radius * 2, height: radius * 2))
            context.clip()
            CanvasRenderer.draw(canvas, in: context, bounds: bounds)
            context.restoreGState()
        } else {
            CanvasRenderer.draw(canvas, in: context, bounds: bounds)
        }
    }

    @objc private func handlePinch(_ recognizer: UIPinchGestureRecognizer) {
        if recognizer.state == .began {
            if activeTouch != nil { onCancel?(); activeTouch = nil }
            pinchStartZoom = zoom
        }
        zoom = min(6, max(1, pinchStartZoom * recognizer.scale))
        setNeedsDisplay()
    }

    private func canvasPoint(_ point: CGPoint) -> CGPoint {
        CGPoint(x: bounds.midX + (point.x - bounds.midX) / zoom,
                y: bounds.midY + (point.y - bounds.midY) / zoom)
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard activeTouch == nil, let touch = touches.first else { return }
        activeTouch = touch
        onBegin?(canvasPoint(touch.location(in: self)))
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = activeTouch, touches.contains(touch) else { return }
        let samples = event?.coalescedTouches(for: touch) ?? [touch]
        onMove?(samples.map { canvasPoint($0.location(in: self)) })
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = activeTouch, touches.contains(touch) else { return }
        activeTouch = nil
        onEnd?(canvasPoint(touch.location(in: self)))
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = activeTouch, touches.contains(touch) else { return }
        activeTouch = nil
        onCancel?()
    }

    deinit { fillDisplayLink?.invalidate() }
}

enum CanvasRenderer {
    static func draw(_ canvas: DrawingCanvasState, in context: CGContext, bounds: CGRect) {
        context.setFillColor(UIColor(rgb: canvas.backgroundColor).cgColor)
        context.fill(bounds)

        drawBackground(canvas.background, in: bounds)

        context.beginTransparencyLayer(auxiliaryInfo: nil)
        context.setLineCap(.round)
        context.setLineJoin(.round)
        for stroke in canvas.strokes {
            draw(stroke, in: context)
        }
        if let activeStroke = canvas.activeStroke {
            draw(activeStroke, in: context)
        }
        context.endTransparencyLayer()
    }

    static func png(_ canvas: DrawingCanvasState, size: CGSize, scale: CGFloat) async -> Data? {
        await Task.detached(priority: .userInitiated) {
            let format = UIGraphicsImageRendererFormat()
            format.scale = scale
            format.opaque = true
            let renderer = UIGraphicsImageRenderer(size: size, format: format)
            return renderer.pngData { context in
                draw(canvas, in: context.cgContext, bounds: CGRect(origin: .zero, size: size))
            }
        }.value
    }

    /// Fits the entire photo inside the canvas while preserving its aspect ratio.
    private static func drawBackground(_ image: UIImage?, in bounds: CGRect) {
        if
            let image,
            image.size.width > 0,
            image.size.height > 0
        {
            let scale = min(bounds.width / image.size.width, bounds.height / image.size.height)
            let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
            let frame = CGRect(
                x: bounds.midX - size.width / 2,
                y: bounds.midY - size.height / 2,
                width: size.width,
                height: size.height
            )
            image.draw(in: frame)
        }
    }

    private static func draw(_ stroke: CanvasStroke, in context: CGContext) {
        context.saveGState()
        if stroke.isEraser { context.setBlendMode(.clear) }
        defer { context.restoreGState() }
        if let dot = stroke.dot {
            let radius = stroke.width / 2
            context.setFillColor(stroke.color)
            context.fillEllipse(in: CGRect(
                x: dot.x - radius,
                y: dot.y - radius,
                width: stroke.width,
                height: stroke.width
            ))
            return
        }

        context.setStrokeColor(stroke.color)
        context.setLineWidth(stroke.width)
        context.addPath(stroke.path)
        context.strokePath()
    }
}
