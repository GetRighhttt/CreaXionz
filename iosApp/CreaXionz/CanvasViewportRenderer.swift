//
//  CanvasViewportRenderer.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import UIKit

/// Re-renders only the visible P3 viewport from document vectors/photo data, avoiding a magnified bitmap.
/// The transform belongs to presentation only; full-document export never calls this service.
enum CanvasViewportRenderer {
    static func image(
        canvas: DrawingCanvasState,
        previousCanvas: DrawingCanvasState?,
        fillProgress: CGFloat,
        documentSize: CGSize,
        viewportSize: CGSize,
        origin: CGPoint,
        zoom: CGFloat,
        displayScale: CGFloat
    ) -> CGImage? {
        guard
            viewportSize.width > 0, viewportSize.height > 0,
            viewportSize.width.isFinite, viewportSize.height.isFinite,
            documentSize.width.isFinite, documentSize.height.isFinite,
            documentSize.width > 0, documentSize.height > 0,
            origin.x.isFinite, origin.y.isFinite, fillProgress.isFinite,
            zoom.isFinite, zoom > 0, displayScale.isFinite, displayScale > 0
        else {
            return nil
        }
        let area = viewportSize.width * viewportSize.height
        guard area.isFinite, area > 0 else { return nil }
        let scale = min(displayScale, sqrt(16_777_216 / area))
        let pixelWidth = ceil(viewportSize.width * scale)
        let pixelHeight = ceil(viewportSize.height * scale)
        guard
            scale.isFinite, scale > 0,
            pixelWidth.isFinite, pixelHeight.isFinite,
            pixelWidth >= 1, pixelHeight >= 1,
            pixelWidth <= 8192, pixelHeight <= 8192,
            pixelWidth * pixelHeight <= 16_777_216
        else {
            return nil
        }
        let width = Int(pixelWidth)
        let height = Int(pixelHeight)
        guard let context = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: AppleColorService.outputSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else {
            return nil
        }
        context.translateBy(x: 0, y: CGFloat(height))
        context.scaleBy(x: scale, y: -scale)
        context.setFillColor(UIColor.secondarySystemBackground.cgColor)
        context.fill(CGRect(origin: .zero, size: viewportSize))
        context.translateBy(x: origin.x, y: origin.y)
        context.scaleBy(x: zoom, y: zoom)
        let documentBounds = CGRect(origin: .zero, size: documentSize)
        context.clip(to: documentBounds)
        UIGraphicsPushContext(context)
        defer { UIGraphicsPopContext() }
        if let previousCanvas, fillProgress < 1 {
            AppleDrawingRenderer.draw(previousCanvas, in: context, bounds: documentBounds)
            context.saveGState()
            let radius = hypot(documentSize.width, documentSize.height) * min(max(fillProgress, 0), 1)
            let point = canvas.fillOrigin
            context.addEllipse(in: CGRect(
                x: point.x - radius, y: point.y - radius,
                width: radius * 2, height: radius * 2
            ))
            context.clip()
            AppleDrawingRenderer.draw(canvas, in: context, bounds: documentBounds)
            context.restoreGState()
        } else {
            AppleDrawingRenderer.draw(canvas, in: context, bounds: documentBounds)
        }
        return context.makeImage()
    }
}
