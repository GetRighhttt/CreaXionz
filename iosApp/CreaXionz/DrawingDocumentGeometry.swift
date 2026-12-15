//
//  DrawingDocumentGeometry.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import Foundation

/// Fixed coordinate extent and output resolution for one in-memory drawing session.
/// Viewport changes must not resize this document or move already recorded stroke points.
struct DrawingDocumentGeometry: Equatable, Sendable {
    let size: CGSize
    let exportScale: CGFloat

    init?(size: CGSize, exportScale: CGFloat) {
        guard
            size.width.isFinite, size.height.isFinite, exportScale.isFinite,
            size.width > 0, size.height > 0, exportScale > 0
        else {
            return nil
        }
        self.size = size
        self.exportScale = exportScale
    }
}
