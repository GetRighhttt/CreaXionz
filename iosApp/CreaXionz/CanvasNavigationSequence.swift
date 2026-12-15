//
//  CanvasNavigationSequence.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import Foundation

/// Keeps navigation suppression independent of the raw touches UIKit may cancel in the drawing view.
/// An asymmetric pinch lift cannot resume drawing until every physical touch in that sequence lifts.
struct CanvasNavigationSequence {
    private(set) var suppressesDrawing = false
    private(set) var physicalTouchCount = 0

    mutating func beginNavigation() { suppressesDrawing = true }

    mutating func updatePhysicalTouchCount(_ count: Int) {
        physicalTouchCount = max(0, count)
    }

    mutating func finishIfPossible(rawTouchesAreEmpty: Bool, nativeNavigationIsActive: Bool) {
        if rawTouchesAreEmpty && physicalTouchCount == 0 && !nativeNavigationIsActive {
            suppressesDrawing = false
        }
    }
}
