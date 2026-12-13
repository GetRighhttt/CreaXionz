//
//  Animation+AppMotion.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/9/26.
//

import SwiftUI

extension Animation {
    static let brushPreviewResize = easeOut(duration: 0.18)
    static let drawingToolSelection = easeOut(duration: 0.18)
    static let editorGuideEntrance = easeOut(duration: 0.2)
    static let editorGuidePageChange = easeInOut(duration: 0.18)
    static let editorChrome = easeInOut(duration: 0.24)
}

extension AnyTransition {
    static let editorHeader = move(edge: .top).combined(with: .opacity)
    static let editorDock = move(edge: .bottom).combined(with: .opacity)
}

enum BackgroundFillMotion {
    static let duration: CFTimeInterval = 0.42
}

enum WordmarkEntranceTiming {
    static let centeredHold = Duration.milliseconds(480)
    static let glideSeconds = 0.42
    static let travelDuration = Duration.seconds(glideSeconds + 0.21)
}

struct WordmarkEntranceMotion {
    var progress: CGFloat = 0
    var rattle: CGFloat = 0
    var backdropOpacity: Double = 1

    var remainingDistance: CGFloat {
        // Match the Android deceleration curve for the glide.
        let remaining = 1 - progress
        return remaining * remaining
    }
}

struct WordmarkEntranceKeyframes: Keyframes {
    var body: some Keyframes<WordmarkEntranceMotion> {
        KeyframeTrack(\.progress) {
            LinearKeyframe(1, duration: WordmarkEntranceTiming.glideSeconds)
        }
        KeyframeTrack(\.rattle) {
            LinearKeyframe(0, duration: WordmarkEntranceTiming.glideSeconds)
            CubicKeyframe(10, duration: 0.035, startVelocity: 0, endVelocity: 0)
            CubicKeyframe(-8, duration: 0.05, startVelocity: 0, endVelocity: 0)
            CubicKeyframe(4, duration: 0.055, startVelocity: 0, endVelocity: 0)
            CubicKeyframe(0, duration: 0.07, startVelocity: 0, endVelocity: 0)
        }
        KeyframeTrack(\.backdropOpacity) {
            LinearKeyframe(1, duration: 0.17)
            LinearKeyframe(0, duration: 0.15)
        }
    }
}
