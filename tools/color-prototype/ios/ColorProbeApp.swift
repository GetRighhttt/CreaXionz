//
//  ColorProbeApp.swift
//  CreaXionz Color Probe
//
//  Created by Stefan Bayne on 12/14/26.
//

import ImageIO
import SwiftUI
import UIKit

/// Runs independently of CreaXionz so prototype checks do not replace a user's drawing session.
@main
struct ColorProbeApp: App {
    var body: some Scene {
        WindowGroup { ColorProbeScreen() }
    }
}

struct ColorProbeScreen: View {
    @State private var report = "Checking color rendering…"
    @State private var pickedColor = Color(uiColor: UIColor(displayP3Red: 0, green: 1, blue: 0, alpha: 1))

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    ColorPicker("Test color", selection: $pickedColor, supportsOpacity: false)
                    RoundedRectangle(cornerRadius: 12).fill(pickedColor).frame(height: 120)
                    Text(report).font(.system(.caption, design: .monospaced)).textSelection(.enabled)
                }
                .padding()
            }
            .navigationTitle("Color Probe")
        }
        .task {
            do { report = try UIKitColorProbe.run() }
            catch { report = "FAILED: \(error)" }
        }
    }
}

enum UIKitColorProbe {
    enum Failure: Error { case unavailable(String), mismatch(String) }

    /// Checks the actual UIKit picker conversion and PNG behavior, saving the observations in Documents.
    @MainActor
    static func run() throws -> String {
        let output = try FileManager.default.url(for: .documentDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
        let color = UIColor(displayP3Red: 0, green: 1, blue: 0, alpha: 1)
        var red: CGFloat = 0
        var green: CGFloat = 0
        var blue: CGFloat = 0
        var alpha: CGFloat = 0
        guard color.getRed(&red, green: &green, blue: &blue, alpha: &alpha), red < 0 else {
            throw Failure.mismatch("Expected valid negative component")
        }
        var lines = [
            "Device: \(UIDevice.current.model)",
            "OS: \(UIDevice.current.systemVersion)",
            "P3 green as extended sRGB:",
            "R \(red), G \(green), B \(blue), A \(alpha)"
        ]
        for (name, range) in [("automatic", UIGraphicsImageRendererFormat.Range.automatic), ("extended", .extended), ("standard", .standard)] {
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            format.opaque = true
            format.preferredRange = range
            let renderer = UIGraphicsImageRenderer(size: CGSize(width: 64, height: 64), format: format)
            let data = renderer.pngData { context in
                lines.append("\(name) context: \(context.cgContext.colorSpace?.name as String? ?? "unknown")")
                color.setFill()
                context.fill(CGRect(x: 0, y: 0, width: 64, height: 64))
            }
            try data.write(to: output.appendingPathComponent(name + ".png"))
            let image = try decode(data)
            let sampled = try sampleP3(image)
            let error = zip(sampled, [CGFloat(0), 1, 0, 1]).map { abs($0 - $1) }.max() ?? 0
            lines.append("\(name): \(image.colorSpace?.name as String? ?? "unknown"), \(image.bitsPerComponent)-bit, max error \(error), pixel \(sampled)")
        }
        guard let p3 = CGColorSpace(name: CGColorSpace.displayP3),
              let context = CGContext(data: nil, width: 64, height: 64, bitsPerComponent: 16, bytesPerRow: 0,
                  space: p3, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue | CGBitmapInfo.byteOrder16Little.rawValue) else {
            throw Failure.unavailable("P3 context")
        }
        context.setFillColor(color.cgColor)
        context.fill(CGRect(x: 0, y: 0, width: 64, height: 64))
        guard let image = context.makeImage() else { throw Failure.unavailable("P3 image") }
        let data = NSMutableData()
        guard let destination = CGImageDestinationCreateWithData(data, "public.png" as CFString, 1, nil) else {
            throw Failure.unavailable("PNG destination")
        }
        CGImageDestinationAddImage(destination, image, nil)
        guard CGImageDestinationFinalize(destination) else { throw Failure.unavailable("PNG encode") }
        try (data as Data).write(to: output.appendingPathComponent("explicit-p3.png"))
        let decoded = try decode(data as Data)
        let sampled = try sampleP3(decoded)
        guard decoded.bitsPerComponent == 16, decoded.colorSpace?.name == p3.name,
              zip(sampled, [CGFloat(0), 1, 0, 1]).allSatisfy({ abs($0 - $1) < 0.001 }) else {
            throw Failure.mismatch("Explicit P3 round trip failed")
        }
        lines.append("Explicit P3: PASS, profile and 16-bit pixel checks")
        let report = lines.joined(separator: "\n")
        try report.write(to: output.appendingPathComponent("report.txt"), atomically: true, encoding: .utf8)
        return report
    }

    static func decode(_ data: Data) throws -> CGImage {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, nil) else {
            throw Failure.unavailable("PNG decode")
        }
        return image
    }

    static func sampleP3(_ image: CGImage) throws -> [CGFloat] {
        guard let p3 = CGColorSpace(name: CGColorSpace.displayP3),
              let context = CGContext(data: nil, width: 1, height: 1, bitsPerComponent: 32, bytesPerRow: 16,
                  space: p3, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
                    | CGBitmapInfo.floatComponents.rawValue | CGBitmapInfo.byteOrder32Little.rawValue),
              let data = context.data else { throw Failure.unavailable("Sample context") }
        context.draw(image, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        let channels = data.assumingMemoryBound(to: Float.self)
        return (0..<4).map { CGFloat(channels[$0]) }
    }
}
