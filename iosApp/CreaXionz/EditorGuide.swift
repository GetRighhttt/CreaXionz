//
//  EditorGuide.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import SwiftUI

struct EditorGuide: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @AccessibilityFocusState private var titleFocused: Bool
    @State private var page = Page.canvas
    @State private var appeared = false
    let theme: EditorTheme

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                Text(page.progress)
                    .font(.subheadline.weight(.semibold))
                Spacer()
                Button {
                    dismiss()
                } label: {
                    Image(systemName: "xmark")
                        .font(.body.weight(.semibold))
                        .frame(width: 44, height: 44)
                        .background(theme.tool, in: Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Close guide")
            }

            ScrollView {
                VStack(alignment: .leading, spacing: 7) {
                    VStack(alignment: .leading, spacing: 14) {
                        Text(page.title)
                            .font(.system(.title2, design: .rounded, weight: .heavy))
                            .accessibilityAddTraits(.isHeader)
                            .accessibilityLabel(Text(page.accessibleTitle))
                            .accessibilityFocused($titleFocused)
                        if page == .canvas {
                            Text("Tap for a dot or drag to draw. Pinch to magnify, then use two fingers to move around the canvas. On Mac, use Hand and drag, or hold Space while dragging. Fit shows the whole drawing again.")
                        } else {
                            guideSection(
                                "Top row",
                                "Share opens the share sheet. Save exports the whole drawing as a PNG, even while zoomed. Photos fits a whole picture behind your drawing."
                            )
                            guideSection(
                                "Drawing tools",
                                "Choose a color and brush size. The color wheel lets you pick a custom color; tap plus to save it, or long-press a saved color to remove it. Turn on Blend for translucent strokes. Switch to Eraser and choose its size to remove marks. Switch to Fill, choose a color, then tap the canvas to color the background. Remove fill restores the paper color without clearing strokes or a photo. With a photo, choose whether the color replaces it or stays behind it. Use Hide drawing tools for more canvas space, then Show tools to bring them back."
                            )
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(22)
                    .background(theme.dock, in: RoundedRectangle(cornerRadius: 28))
                    .overlay {
                        RoundedRectangle(cornerRadius: 28).strokeBorder(theme.border)
                            .allowsHitTesting(false)
                    }
                    .contentTransition(.opacity)

                    Circle().fill(theme.dock).strokeBubble(theme.border).frame(width: 18, height: 18)
                        .padding(.leading, 30)
                    Circle().fill(theme.dock).strokeBubble(theme.border).frame(width: 9, height: 9)
                        .padding(.leading, 18)
                }
                .scaleEffect(appeared || reduceMotion ? 1 : 0.96, anchor: .topLeading)
                .opacity(appeared || reduceMotion ? 1 : 0)
            }
            .id(page)
            .onAppear { titleFocused = true }

            HStack(spacing: 12) {
                if page == .controls {
                    Button("Back") { move(to: .canvas) }
                        .frame(minHeight: 44)
                }
                Spacer()
                Button {
                    if page == .canvas {
                        move(to: .controls)
                    } else {
                        dismiss()
                    }
                } label: {
                    Text(page == .canvas ? "Next" : "Done")
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .tint(theme.brand)
                .foregroundStyle(theme.onBrand)
            }

            ViewThatFits(in: .horizontal) {
                HStack(spacing: 20) { helpLinks }
                VStack(alignment: .leading, spacing: 0) { helpLinks }
            }
            .font(.footnote)
        }
        .foregroundStyle(theme.ink)
        .padding(24)
        .presentationDetents([.medium, .large])
        .presentationBackground(theme.surround)
        .onAppear {
            withAnimation(reduceMotion ? nil : .editorGuideEntrance) { appeared = true }
        }
    }

    @ViewBuilder
    private var helpLinks: some View {
        Link("Privacy policy", destination: URL(string: "https://github.com/GetRighhttt/GRDrawingApp/blob/master/PRIVACY.md")!)
            .frame(minHeight: 44)
        Link("Support", destination: URL(string: "https://github.com/GetRighhttt/GRDrawingApp/blob/master/docs/support.md")!)
            .frame(minHeight: 44)
    }

    private func guideSection(_ title: LocalizedStringKey, _ body: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title).font(.headline)
            Text(body)
        }
    }

    private func move(to nextPage: Page) {
        withAnimation(reduceMotion ? nil : .editorGuidePageChange) { page = nextPage }
    }

    private enum Page {
        case canvas, controls

        var title: LocalizedStringKey { self == .canvas ? "Your canvas" : "Your tools" }
        var progress: LocalizedStringKey { self == .canvas ? "1 of 2" : "2 of 2" }
        var accessibleTitle: LocalizedStringKey {
            self == .canvas ? "Your canvas, step 1 of 2" : "Your tools, step 2 of 2"
        }
    }
}

private extension View {
    func strokeBubble(_ color: Color) -> some View {
        overlay { Circle().strokeBorder(color) }
            .accessibilityHidden(true)
    }
}
