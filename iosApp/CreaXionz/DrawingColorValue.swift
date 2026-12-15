//
//  DrawingColorValue.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import Foundation

/// A Swift value snapshot of shared extended sRGB components, safe to persist and pass to export work.
struct DrawingColorValue: Codable, Hashable, Sendable {
    let red: Float
    let green: Float
    let blue: Float
    let alpha: Float

    var isValid: Bool {
        red.isFinite && green.isFinite && blue.isFinite
            && alpha.isFinite && (0...1).contains(alpha)
    }

    init(red: Float, green: Float, blue: Float, alpha: Float = 1) {
        self.red = red
        self.green = green
        self.blue = blue
        self.alpha = alpha
    }

    /// Decodes an existing palette or saved RGB integer as sRGB, preserving its meaning.
    init(rgb: UInt32) {
        self.init(
            red: Float((rgb >> 16) & 255) / 255,
            green: Float((rgb >> 8) & 255) / 255,
            blue: Float(rgb & 255) / 255
        )
    }
}
