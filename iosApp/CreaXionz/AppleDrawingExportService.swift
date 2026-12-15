//
//  AppleDrawingExportService.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import ImageIO
import UniformTypeIdentifiers
import UIKit

enum AppleDrawingExportError: Error {
    case invalidDimensions
    case allocationFailed
    case encodingFailed
}

/// Encodes the same P3 composition used for display as a profiled 16-bit SDR PNG.
/// Cancellation propagates to the worker and is checked before rendering and before encoding.
enum AppleDrawingExportService {
    static func png(_ canvas: DrawingCanvasState, size: CGSize, scale: CGFloat) async throws -> Data {
        let worker = Task.detached(priority: .userInitiated) {
            try Task.checkCancellation()
            let image = try AppleDrawingRenderer.image(canvas, size: size, scale: scale)
            try Task.checkCancellation()
            let data = NSMutableData()
            guard let destination = CGImageDestinationCreateWithData(data, UTType.png.identifier as CFString, 1, nil) else {
                throw AppleDrawingExportError.encodingFailed
            }
            CGImageDestinationAddImage(destination, image, nil)
            guard CGImageDestinationFinalize(destination) else { throw AppleDrawingExportError.encodingFailed }
            try Task.checkCancellation()
            return data as Data
        }
        return try await withTaskCancellationHandler {
            try await worker.value
        } onCancel: {
            worker.cancel()
        }
    }
}
