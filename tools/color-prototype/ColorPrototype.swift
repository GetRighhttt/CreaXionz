//
//  ColorPrototype.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

/// Verifies a floating-point working canvas and a profiled 16-bit Display P3 PNG round trip.
/// Run on macOS with the output directory as the first argument. This is not app UI verification.
@main
struct ColorPrototype {
    enum Failure: Error { case unavailable(String), mismatch(String) }

    struct Sample: Codable {
        let name: String
        let sourceP3: [Double]
        let extendedSRGB: [Double]
        let reopenedP3: [Double]
        let clippedP3: [Double]
        let maximumRoundTripError: Double
    }

    static let width = 128
    static let height = 64

    static func main() throws {
        let output = URL(fileURLWithPath: CommandLine.arguments.dropFirst().first ?? "/tmp/creaxionz-color-prototype")
        try FileManager.default.createDirectory(at: output, withIntermediateDirectories: true)
        guard
            let p3 = CGColorSpace(name: CGColorSpace.displayP3),
            let extended = CGColorSpace(name: CGColorSpace.extendedSRGB),
            let srgb = CGColorSpace(name: CGColorSpace.sRGB)
        else { throw Failure.unavailable("Color spaces") }

        let inputs: [(String, [CGFloat])] = [
            ("p3-green", [0, 1, 0, 1]),
            ("p3-red", [1, 0, 0, 1]),
            ("p3-orange", [1, 0.5, 0, 1]),
            ("muted-blue", [0.2, 0.4, 0.7, 1])
        ]
        var results: [Sample] = []
        for (name, components) in inputs {
            guard
                let original = CGColor(colorSpace: p3, components: components),
                let working = original.converted(to: extended, intent: .relativeColorimetric, options: nil),
                let channels = working.components
            else { throw Failure.unavailable("Input conversion") }

            let canvas = try makeContext(space: extended, floatingPoint: true)
            canvas.setFillColor(working)
            canvas.fill(CGRect(x: 0, y: 0, width: width, height: height))
            guard let workingImage = canvas.makeImage() else { throw Failure.unavailable("Working image") }

            let exported = try makeContext(space: p3, floatingPoint: false)
            exported.draw(workingImage, in: CGRect(x: 0, y: 0, width: width, height: height))
            guard let image = exported.makeImage() else { throw Failure.unavailable("Export image") }
            let url = output.appendingPathComponent(name + ".png")
            try writePNG(image, to: url)
            let decoded = try reopenPNG(url)
            guard decoded.colorSpace?.name == p3.name, decoded.bitsPerComponent == 16 else {
                throw Failure.mismatch("Missing Display P3 profile or 16-bit PNG: \(name)")
            }
            let reopened = try pixel(decoded, in: p3)
            let error = zip(components, reopened).map { abs(Double($0 - $1)) }.max() ?? 0
            guard error < 0.001 else { throw Failure.mismatch("Color changed: \(name): \(error)") }

            let clippedChannels = channels.prefix(3).map { min(max($0, 0), 1) } + [CGFloat(1)]
            guard let clipped = CGColor(colorSpace: srgb, components: clippedChannels),
                  let clippedInP3 = clipped.converted(to: p3, intent: .relativeColorimetric, options: nil)?.components else {
                throw Failure.unavailable("Clipped comparison")
            }
            let comparison = try makeContext(space: p3, floatingPoint: false)
            comparison.setFillColor(original)
            comparison.fill(CGRect(x: 0, y: 0, width: width / 2, height: height))
            comparison.setFillColor(clipped)
            comparison.fill(CGRect(x: width / 2, y: 0, width: width / 2, height: height))
            guard let comparisonImage = comparison.makeImage() else { throw Failure.unavailable("Comparison image") }
            try writePNG(comparisonImage, to: output.appendingPathComponent(name + "-original-left-clipped-right.png"))
            results.append(Sample(
                name: name,
                sourceP3: components.map(Double.init),
                extendedSRGB: channels.map(Double.init),
                reopenedP3: reopened.map(Double.init),
                clippedP3: clippedInP3.map(Double.init),
                maximumRoundTripError: error
            ))
        }
        try verifyCompositing(p3: p3, extended: extended, output: output)
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        try encoder.encode(results).write(to: output.appendingPathComponent("results.json"))
        print("Passed \(results.count) color round trips, profile/bit-depth checks, and compositing checks.")
        for result in results {
            print("\(result.name): extended sRGB \(result.extendedSRGB), max PNG error \(result.maximumRoundTripError)")
        }
        print("Output: \(output.path)")
    }

    /// Uses floating-point components for the working image and unsigned 16-bit components for PNG output.
    static func makeContext(space: CGColorSpace, floatingPoint: Bool) throws -> CGContext {
        let bits = floatingPoint ? 32 : 16
        let info = CGImageAlphaInfo.premultipliedLast.rawValue
            | (floatingPoint ? CGBitmapInfo.floatComponents.rawValue | CGBitmapInfo.byteOrder32Little.rawValue
                             : CGBitmapInfo.byteOrder16Little.rawValue)
        guard let context = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: bits,
            bytesPerRow: 0, space: space, bitmapInfo: info
        ) else { throw Failure.unavailable("Bitmap context") }
        return context
    }

    static func writePNG(_ image: CGImage, to url: URL) throws {
        guard let destination = CGImageDestinationCreateWithURL(url as CFURL, UTType.png.identifier as CFString, 1, nil) else {
            throw Failure.unavailable("PNG destination")
        }
        CGImageDestinationAddImage(destination, image, nil)
        guard CGImageDestinationFinalize(destination) else { throw Failure.unavailable("PNG encoding") }
    }

    static func reopenPNG(_ url: URL) throws -> CGImage {
        guard
            let source = CGImageSourceCreateWithURL(url as CFURL, nil),
            let image = CGImageSourceCreateImageAtIndex(source, 0, nil)
        else { throw Failure.unavailable("PNG decoding") }
        return image
    }

    /// Samples the center after color-managed decoding into a known RGBA floating-point layout.
    static func pixel(_ image: CGImage, in space: CGColorSpace, x: Int = width / 2, y: Int = height / 2) throws -> [CGFloat] {
        let context = try makeContext(space: space, floatingPoint: true)
        context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
        guard let data = context.data else { throw Failure.unavailable("Pixel data") }
        let row = data.advanced(by: y * context.bytesPerRow).assumingMemoryBound(to: Float.self)
        return (0..<4).map { CGFloat(row[x * 4 + $0]) }
    }

    /// Compares native P3 drawing with the same colors routed through extended sRGB, including erasing.
    static func verifyCompositing(p3: CGColorSpace, extended: CGColorSpace, output: URL) throws {
        let reference = try makeContext(space: p3, floatingPoint: true)
        let working = try makeContext(space: p3, floatingPoint: true)
        for (context, space) in [(reference, p3), (working, extended)] {
            guard let green = CGColor(colorSpace: p3, components: [0, 1, 0, 1])?.converted(to: space, intent: .relativeColorimetric, options: nil),
                  let red = CGColor(colorSpace: p3, components: [1, 0, 0, 0.5])?.converted(to: space, intent: .relativeColorimetric, options: nil) else {
                throw Failure.unavailable("Composite colors")
            }
            context.setFillColor(green)
            context.fill(CGRect(x: 0, y: 0, width: width, height: height))
            context.beginTransparencyLayer(auxiliaryInfo: nil)
            context.setStrokeColor(red)
            context.setLineWidth(40)
            context.move(to: CGPoint(x: 0, y: height / 2))
            context.addLine(to: CGPoint(x: width, y: height / 2))
            context.strokePath()
            context.setBlendMode(.clear)
            context.fill(CGRect(x: 0, y: 0, width: 8, height: 8))
            context.setBlendMode(.normal)
            context.endTransparencyLayer()
        }
        guard let referenceImage = reference.makeImage(), let workingImage = working.makeImage() else {
            throw Failure.unavailable("Composite image")
        }
        let expected = try pixel(referenceImage, in: p3)
        let actual = try pixel(workingImage, in: p3)
        let error = zip(expected, actual).map { abs($0 - $1) }.max() ?? 0
        guard error < 0.002 else { throw Failure.mismatch("Blending changed: \(error)") }
        let cleared = try pixel(workingImage, in: p3, x: 4, y: 4)
        guard abs(cleared[0]) < 0.002, abs(cleared[1] - 1) < 0.002,
              abs(cleared[2]) < 0.002, abs(cleared[3] - 1) < 0.002 else {
            throw Failure.mismatch("Eraser changed the background: \(cleared)")
        }
        let export = try makeContext(space: p3, floatingPoint: false)
        export.draw(workingImage, in: CGRect(x: 0, y: 0, width: width, height: height))
        guard let image = export.makeImage() else { throw Failure.unavailable("Composite export") }
        let url = output.appendingPathComponent("blended-stroke.png")
        try writePNG(image, to: url)
        let reopened = try pixel(reopenPNG(url), in: p3)
        guard zip(expected, reopened).allSatisfy({ abs($0 - $1) < 0.002 }) else {
            throw Failure.mismatch("PNG blending changed")
        }
    }
}
