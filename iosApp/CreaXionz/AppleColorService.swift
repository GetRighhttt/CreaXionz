//
//  AppleColorService.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import CoreGraphics
import DrawingShared

/// Converts at the platform boundary; valid extended-range RGB values are never clipped here.
enum AppleColorService {
    // These system-defined spaces are available on every supported OS version.
    static let workingSpace = CGColorSpace(name: CGColorSpace.extendedSRGB)!
    static let outputSpace = CGColorSpace(name: CGColorSpace.displayP3)!

    static func value(from color: CGColor) -> DrawingColorValue? {
        guard
            let converted = color.converted(to: workingSpace, intent: .relativeColorimetric, options: nil),
            let components = converted.components,
            components.count == 4
        else {
            return nil
        }
        let value = DrawingColorValue(
            red: Float(components[0]), green: Float(components[1]),
            blue: Float(components[2]), alpha: Float(components[3])
        )
        return value.isValid ? value : nil
    }

    static func color(from value: DrawingColorValue) -> CGColor {
        precondition(value.isValid)
        return CGColor(colorSpace: workingSpace, components: [
            CGFloat(value.red), CGFloat(value.green), CGFloat(value.blue), CGFloat(value.alpha)
        ])!
    }

    static func sharedColor(from value: DrawingColorValue, opacity: Float = 1) -> DrawingColor {
        precondition(value.isValid && opacity.isFinite && (0...1).contains(opacity))
        return DrawingColor(red: value.red, green: value.green, blue: value.blue, alpha: value.alpha * opacity)
    }

    static func value(from color: DrawingColor) -> DrawingColorValue {
        DrawingColorValue(red: color.red, green: color.green, blue: color.blue, alpha: color.alpha)
    }
}
