//
//  DrawingEditorState.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import SwiftUI
import UIKit

struct DrawingEditorState {
    var canvas = DrawingCanvasState()
    var document: DrawingDocumentGeometry?
    var selectedColor = BrushColor.palette[0]
    var savedColors: [BrushColor] = []
    var blendsColors = false
    var brushSize = BrushSize.medium
    var tool = DrawingTool.brush
    var eraserSize = EraserSize.medium
    var pendingBackgroundFill: BackgroundFill?
    var canUndo = false
    var canRedo = false
    var isLoadingPhoto = false
    var isPreparingExport = false
    var export: DrawingExport?
    var notice: EditorNotice?
}

struct DrawingCanvasState: Sendable {
    static let paperColor = DrawingColorValue(rgb: 0xFFFEF7)

    var background: UIImage?
    var backgroundColor = paperColor
    var fillOrigin: CGPoint = .zero
    var fillRevision = 0
    var strokes: [CanvasStroke] = []
    var activeStroke: CanvasStroke?
}

/// The active canvas action; fill changes the background without creating a stroke.
enum DrawingTool: Hashable {
    case brush, eraser, fill
}

/// Captures the color at tap time while the photo choice is pending.
struct BackgroundFill {
    let point: CGPoint
    let color: DrawingColorValue
}

/// Shares completed paths with background PNG rendering; paths are never mutated after publication.
struct CanvasStroke: @unchecked Sendable {
    let path: CGPath
    let dot: CGPoint?
    let color: CGColor
    let width: CGFloat
    let isEraser: Bool
}

struct BrushColor: Identifiable, Equatable, Sendable {
    let value: DrawingColorValue
    let name: LocalizedStringResource

    var id: DrawingColorValue { value }
    var color: Color { Color(cgColor: AppleColorService.color(from: value)) }

    init(id: UInt32, name: LocalizedStringResource) {
        value = DrawingColorValue(rgb: id)
        self.name = name
    }

    private init(value: DrawingColorValue) {
        self.value = value
        name = "Saved color"
    }

    static func custom(_ value: DrawingColorValue) -> Self {
        Self(value: value)
    }

    static let palette: [Self] = [
        .init(id: 0x111827, name: "Black"),
        .init(id: 0xDC2626, name: "Red"),
        .init(id: 0xEA580C, name: "Orange"),
        .init(id: 0xFACC15, name: "Yellow"),
        .init(id: 0x16A34A, name: "Green"),
        .init(id: 0x0891B2, name: "Teal"),
        .init(id: 0x2563EB, name: "Blue"),
        .init(id: 0x7C3AED, name: "Purple"),
        .init(id: 0xDB2777, name: "Pink"),
        .init(id: 0xFFFFFF, name: "White")
    ]

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.value == rhs.value
    }
}

enum BrushSize: CGFloat, CaseIterable, Identifiable {
    case fine = 1
    case verySmall = 2
    case extraSmall = 4
    case small = 8
    case medium = 12
    case large = 20
    case extraLarge = 32
    case huge = 48
    case massive = 64

    var id: Self { self }

    var title: LocalizedStringKey {
        switch self {
        case .fine: "Fine"
        case .verySmall: "Very small"
        case .extraSmall: "Extra small"
        case .small: "Small"
        case .medium: "Medium"
        case .large: "Large"
        case .extraLarge: "Extra large"
        case .huge: "Huge"
        case .massive: "Massive"
        }
    }
}

enum EraserSize: CGFloat, CaseIterable, Identifiable {
    case fine = 8
    case small = 16
    case medium = 32
    case large = 64
    case extraLarge = 96

    var id: Self { self }

    var title: LocalizedStringKey {
        switch self {
        case .fine: "Fine"
        case .small: "Small"
        case .medium: "Medium"
        case .large: "Large"
        case .extraLarge: "Extra large"
        }
    }
}

enum EditorNotice: Identifiable {
    case backgroundFailed
    case drawingSaved
    case exportFailed

    var id: Self { self }

    var title: LocalizedStringKey {
        switch self {
        case .backgroundFailed: "Couldn’t load the photo"
        case .drawingSaved: "Drawing saved"
        case .exportFailed: "Couldn’t save the drawing"
        }
    }
}

struct EditorTheme {
    let isDark: Bool

    static let paper = UIColor(rgb: 0xFFFEF7)

    var surround: Color { color(light: 0xF1EDE3, dark: 0x191916) }
    var dock: Color { color(light: 0xFAF7EF, dark: 0x24231F) }
    var ink: Color { color(light: 0x27251F, dark: 0xF2EFE4) }
    var border: Color { color(light: 0xDDD8CC, dark: 0x423F37) }
    var tool: Color { color(light: 0xEDE7D9, dark: 0x39362E) }
    var danger: Color { color(light: 0xA22C29, dark: 0xFFA8A2) }
    var brand: Color { color(light: 0x5B5BD6, dark: 0xC4C3FF) }
    var onBrand: Color { color(light: 0xFFFFFF, dark: 0x2C2B75) }

    private func color(light: UInt32, dark: UInt32) -> Color {
        Color(uiColor: UIColor(rgb: isDark ? dark : light))
    }
}

extension UIColor {
    convenience init(rgb: UInt32, alpha: CGFloat = 1) {
        self.init(
            red: CGFloat((rgb >> 16) & 0xFF) / 255,
            green: CGFloat((rgb >> 8) & 0xFF) / 255,
            blue: CGFloat(rgb & 0xFF) / 255,
            alpha: alpha
        )
    }
}
