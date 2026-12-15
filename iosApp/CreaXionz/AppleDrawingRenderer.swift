//
//  AppleDrawingRenderer.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import UIKit

/// Renders the same P3 image for the onscreen canvas and exported output.
enum AppleDrawingRenderer {
    /// Creates an SDR Display P3 canvas; coordinates remain in top-left-origin points.
    /// Limits bitmap allocation to 16 megapixels and throws rather than trapping on invalid geometry.
    static func image(
        _ canvas: DrawingCanvasState,
        size: CGSize,
        scale: CGFloat,
        bitsPerComponent: Int = 16
    ) throws -> CGImage {
        guard bitsPerComponent == 8 || bitsPerComponent == 16 else {
            throw AppleDrawingExportError.invalidDimensions
        }
        let dimensions = try pixelDimensions(size: size, scale: scale)
        let info = CGImageAlphaInfo.premultipliedLast.rawValue
            | (bitsPerComponent == 16 ? CGBitmapInfo.byteOrder16Little.rawValue : CGBitmapInfo.byteOrderDefault.rawValue)
        guard let context = CGContext(
            data: nil, width: dimensions.width, height: dimensions.height,
            bitsPerComponent: bitsPerComponent, bytesPerRow: 0,
            space: AppleColorService.outputSpace, bitmapInfo: info
        ) else {
            throw AppleDrawingExportError.allocationFailed
        }
        context.translateBy(x: 0, y: CGFloat(dimensions.height))
        context.scaleBy(x: scale, y: -scale)
        UIGraphicsPushContext(context)
        defer { UIGraphicsPopContext() }
        draw(canvas, in: context, bounds: CGRect(origin: .zero, size: size))
        guard let image = context.makeImage() else { throw AppleDrawingExportError.allocationFailed }
        return image
    }

    private static func pixelDimensions(size: CGSize, scale: CGFloat) throws -> (width: Int, height: Int) {
        guard
            size.width.isFinite, size.height.isFinite, scale.isFinite,
            size.width > 0, size.height > 0, scale > 0
        else {
            throw AppleDrawingExportError.invalidDimensions
        }
        let pixelWidth = ceil(size.width * scale)
        let pixelHeight = ceil(size.height * scale)
        guard
            pixelWidth.isFinite, pixelHeight.isFinite,
            pixelWidth >= 1, pixelHeight >= 1,
            pixelWidth <= 8192, pixelHeight <= 8192,
            pixelWidth * pixelHeight <= 16_777_216
        else {
            throw AppleDrawingExportError.invalidDimensions
        }
        return (Int(pixelWidth), Int(pixelHeight))
    }

    /// Draws in fixed document coordinates after the caller applies its viewport or export transform.
    /// Clipping keeps marks on the paper when the viewport also displays the surrounding workspace.
    static func draw(_ canvas: DrawingCanvasState, in context: CGContext, bounds: CGRect) {
        context.saveGState()
        defer { context.restoreGState() }
        context.clip(to: bounds)
        context.setFillColor(AppleColorService.color(from: canvas.backgroundColor))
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

    /// Fits the complete oriented photo inside the fixed document, retaining paper margins.
    /// Uses document bounds rather than viewport bounds so pan, zoom, and export share the same placement.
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
