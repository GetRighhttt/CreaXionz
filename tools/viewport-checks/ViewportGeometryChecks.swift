//
//  ViewportGeometryChecks.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import CoreGraphics
import Foundation

/// Exercises the production Fit/occlusion/bounds geometry without launching a simulator.
@main
struct ViewportGeometryChecks {
    static func main() {
        let document = CGSize(width: 1000, height: 800)
        let viewport = CGSize(width: 1000, height: 800)
        let obscured = CanvasViewportInsets(top: 100, bottom: 150)
        let usable = CanvasViewportGeometry.usableRect(viewport: viewport, obscured: obscured)
        precondition(usable == CGRect(x: 0, y: 100, width: 1000, height: 550))
        precondition(CanvasViewportGeometry.fitScale(document: document, usable: usable.size) == 0.6875)
        precondition(CanvasViewportGeometry.fitScale(document: .zero, usable: usable.size) == nil)
        precondition(CanvasViewportGeometry.fitScale(document: CGSize(width: CGFloat.infinity, height: 1), usable: usable.size) == nil)
        let fitted = CGSize(width: 687.5, height: 550)
        let insets = CanvasViewportGeometry.centeredInsets(content: fitted, usable: usable.size, obscured: obscured)
        precondition(insets == CanvasViewportInsets(top: 100, left: 156.25, bottom: 150, right: 156.25))
        let centered = CanvasViewportGeometry.constrainedOffset(
            CGPoint(x: 500, y: 500), content: fitted, viewport: viewport, insets: insets
        )
        precondition(centered == CGPoint(x: -156.25, y: -100))
        let zoomed = CGSize(width: 1375, height: 1100)
        let zoomedInsets = CanvasViewportGeometry.centeredInsets(content: zoomed, usable: usable.size, obscured: obscured)
        let topLeft = CanvasViewportGeometry.constrainedOffset(
            CGPoint(x: -5000, y: -5000), content: zoomed, viewport: viewport, insets: zoomedInsets
        )
        let bottomRight = CanvasViewportGeometry.constrainedOffset(
            CGPoint(x: 5000, y: 5000), content: zoomed, viewport: viewport, insets: zoomedInsets
        )
        precondition(topLeft == CGPoint(x: 0, y: -100))
        precondition(bottomRight == CGPoint(x: 375, y: 450))
        // At both extremes, the canvas edge aligns with the unobscured region, not beneath the tools.
        precondition(0 - topLeft.y == usable.minY)
        precondition(zoomed.height - bottomRight.y == usable.maxY)
        let oversized = CanvasViewportGeometry.usableRect(
            viewport: CGSize(width: 100, height: 100),
            obscured: CanvasViewportInsets(top: 500, left: -30, bottom: 500, right: .nan)
        )
        precondition(oversized == CGRect(x: 0, y: 49.5, width: 100, height: 1))
        precondition(CanvasViewportGeometry.usableRect(viewport: .zero, obscured: obscured) == .zero)
        var sequence = CanvasNavigationSequence()
        sequence.updatePhysicalTouchCount(1)
        precondition(!sequence.suppressesDrawing) // Ordinary drawing is never blocked by the observer.
        sequence.updatePhysicalTouchCount(2)
        sequence.beginNavigation()
        sequence.finishIfPossible(rawTouchesAreEmpty: true, nativeNavigationIsActive: true)
        precondition(sequence.suppressesDrawing)
        sequence.updatePhysicalTouchCount(1)
        // UIKit canceled raw delivery and the pinch ended, but a physical finger is still down.
        sequence.finishIfPossible(rawTouchesAreEmpty: true, nativeNavigationIsActive: false)
        precondition(sequence.suppressesDrawing)
        sequence.updatePhysicalTouchCount(2) // A newly added finger must not start a stroke.
        sequence.finishIfPossible(rawTouchesAreEmpty: true, nativeNavigationIsActive: false)
        precondition(sequence.suppressesDrawing)
        sequence.updatePhysicalTouchCount(0)
        sequence.finishIfPossible(rawTouchesAreEmpty: true, nativeNavigationIsActive: false)
        precondition(!sequence.suppressesDrawing)
        print("PASS: asymmetric navigation lift and new-finger suppression")
        print("PASS: Fit, invalid documents, centered margins, pan bounds, and tool occlusion")
    }
}
