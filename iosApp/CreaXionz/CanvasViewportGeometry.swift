//
//  CanvasViewportGeometry.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import CoreGraphics

/// Insets occupied by drawing controls, independent of UIKit so viewport bounds can be tested directly.
struct CanvasViewportInsets: Equatable {
    var top: CGFloat = 0
    var left: CGFloat = 0
    var bottom: CGFloat = 0
    var right: CGFloat = 0
}

/// Geometry for a movable viewport over a fixed logical drawing; it never changes document coordinates.
enum CanvasViewportGeometry {
    /// Reserves a usable region even when accessibility-sized controls exceed the viewport.
    /// Non-finite/negative inputs are ignored; oversized opposing insets shrink proportionally.
    static func sanitizedInsets(viewport: CGSize, obscured: CanvasViewportInsets) -> CanvasViewportInsets {
        guard viewport.width.isFinite, viewport.height.isFinite,
              viewport.width > 0, viewport.height > 0 else { return CanvasViewportInsets() }
        func pair(_ first: CGFloat, _ second: CGFloat, dimension: CGFloat) -> (CGFloat, CGFloat) {
            let limit = max(0, dimension - 1)
            let a = first.isFinite ? min(max(first, 0), limit) : 0
            let b = second.isFinite ? min(max(second, 0), limit) : 0
            let total = a + b
            let factor = total > limit ? limit / total : 1
            return (a * factor, b * factor)
        }
        let horizontal = pair(obscured.left, obscured.right, dimension: viewport.width)
        let vertical = pair(obscured.top, obscured.bottom, dimension: viewport.height)
        return CanvasViewportInsets(top: vertical.0, left: horizontal.0, bottom: vertical.1, right: horizontal.1)
    }

    static func usableRect(viewport: CGSize, obscured: CanvasViewportInsets) -> CGRect {
        guard viewport.width.isFinite, viewport.height.isFinite,
              viewport.width > 0, viewport.height > 0 else { return .zero }
        let insets = sanitizedInsets(viewport: viewport, obscured: obscured)
        return CGRect(
            x: insets.left, y: insets.top,
            width: viewport.width - insets.left - insets.right,
            height: viewport.height - insets.top - insets.bottom
        )
    }

    static func fitScale(document: CGSize, usable: CGSize) -> CGFloat? {
        guard
            document.width.isFinite, document.height.isFinite,
            usable.width.isFinite, usable.height.isFinite,
            document.width > 0, document.height > 0,
            usable.width > 0, usable.height > 0
        else {
            return nil
        }
        let scale = min(usable.width / document.width, usable.height / document.height)
        return scale.isFinite && scale > 0 ? scale : nil
    }

    static func centeredInsets(content: CGSize, usable: CGSize, obscured: CanvasViewportInsets) -> CanvasViewportInsets {
        let horizontal = max(0, (usable.width - content.width) / 2)
        let vertical = max(0, (usable.height - content.height) / 2)
        return CanvasViewportInsets(
            top: obscured.top + vertical, left: obscured.left + horizontal,
            bottom: obscured.bottom + vertical, right: obscured.right + horizontal
        )
    }

    static func constrainedOffset(
        _ proposed: CGPoint,
        content: CGSize,
        viewport: CGSize,
        insets: CanvasViewportInsets
    ) -> CGPoint {
        let minimum = CGPoint(x: -insets.left, y: -insets.top)
        let maximum = CGPoint(
            x: max(minimum.x, content.width - viewport.width + insets.right),
            y: max(minimum.y, content.height - viewport.height + insets.bottom)
        )
        return CGPoint(
            x: min(max(proposed.x, minimum.x), maximum.x),
            y: min(max(proposed.y, minimum.y), maximum.y)
        )
    }
}

struct CanvasViewportStatus: Equatable {
    var magnification: CGFloat = 1
    var isAtFit = true
    static let initial = CanvasViewportStatus()
}

struct CanvasViewportRequest: Equatable {
    enum Action: Equatable {
        case fit, zoomIn, zoomOut, panLeft, panRight, panUp, panDown
    }

    let id: Int
    let action: Action
}
