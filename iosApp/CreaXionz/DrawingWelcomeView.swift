import SwiftUI

struct DrawingWelcomeView: View {
    @Environment(\.colorScheme) private var colorScheme
    let onStartDrawing: (DrawingWelcomeViewModel.StartOption) -> Void

    private var theme: EditorTheme { EditorTheme(isDark: colorScheme == .dark) }

    var body: some View {
        GeometryReader { viewport in
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    EditorWordmark()
                        .accessibilityAddTraits(.isHeader)

                    preview(height: min(480, max(180, viewport.size.height * 0.54)))

                    Text("Sketch from scratch or draw over a photo.")
                        .font(.title3.weight(.semibold))
                        .fixedSize(horizontal: false, vertical: true)

                    actions
                }
                .padding(.horizontal, 24)
                .padding(.vertical, 20)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity, minHeight: viewport.size.height)
            }
        }
        .foregroundStyle(theme.ink)
        .background(theme.surround.ignoresSafeArea())
    }

    private func preview(height: CGFloat) -> some View {
        let frame = RoundedRectangle(cornerRadius: 24)

        return VStack(alignment: .leading, spacing: 10) {
            Color.clear
                .frame(height: height)
                .overlay {
                    Image(.welcomeSample)
                        .resizable()
                        .scaledToFill()
                }
                .overlay { SamplePhotoMarkup() }
                .clipShape(RoundedRectangle(cornerRadius: 16))

            HStack(spacing: 8) {
                swatch(.white)
                swatch(BrushColor.palette[3].color)
                swatch(BrushColor.palette[8].color)
            }
            .padding(.horizontal, 4)
        }
        .padding(8)
        .background(theme.dock, in: frame)
        .overlay { frame.strokeBorder(theme.border) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Example drawing with colorful doodles over a camper van photo")
        .accessibilityAddTraits(.isImage)
    }

    private func swatch(_ color: Color) -> some View {
        Circle()
            .fill(color)
            .frame(width: 16, height: 16)
            .overlay { Circle().strokeBorder(theme.border) }
    }

    private var actions: some View {
        VStack(spacing: 10) {
            Button {
                onStartDrawing(.blankCanvas)
            } label: {
                actionLabel("Start Drawing")
                    .foregroundStyle(theme.onBrand)
                    .background(theme.brand, in: RoundedRectangle(cornerRadius: 15))
            }

            Button {
                onStartDrawing(.samplePhoto)
            } label: {
                actionLabel("Try a Sample Photo")
                    .foregroundStyle(theme.ink)
                    .background(theme.dock, in: RoundedRectangle(cornerRadius: 15))
                    .overlay { RoundedRectangle(cornerRadius: 15).strokeBorder(theme.border) }
            }
        }
        .buttonStyle(.plain)
    }

    private func actionLabel(_ title: LocalizedStringKey) -> some View {
        Text(title)
            .font(.body.weight(.semibold))
            .multilineTextAlignment(.center)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 48)
            .contentShape(Rectangle())
    }
}

private struct SamplePhotoMarkup: View {
    var body: some View {
        Canvas { context, size in
            let style = StrokeStyle(
                lineWidth: min(size.width, size.height) * 0.019,
                lineCap: .round,
                lineJoin: .round
            )
            let unit = CGAffineTransform(scaleX: size.width, y: size.height)
            let trail = Path { path in
                path.move(to: CGPoint(x: 0.19, y: 0.51))
                path.addQuadCurve(to: CGPoint(x: 0.58, y: 0.36), control: CGPoint(x: 0.36, y: 0.29))
                path.addQuadCurve(to: CGPoint(x: 0.78, y: 0.29), control: CGPoint(x: 0.72, y: 0.40))
                path.move(to: CGPoint(x: 0.68, y: 0.31))
                path.addLines([CGPoint(x: 0.78, y: 0.29), CGPoint(x: 0.80, y: 0.38)])
            }
            context.stroke(trail.applying(unit), with: .color(.white), style: style)

            let sparkles = Path { path in
                path.move(to: CGPoint(x: 0.24, y: 0.22))
                path.addLine(to: CGPoint(x: 0.24, y: 0.32))
                path.move(to: CGPoint(x: 0.18, y: 0.27))
                path.addLine(to: CGPoint(x: 0.30, y: 0.27))
                path.move(to: CGPoint(x: 0.64, y: 0.49))
                path.addLine(to: CGPoint(x: 0.70, y: 0.53))
                path.move(to: CGPoint(x: 0.70, y: 0.49))
                path.addLine(to: CGPoint(x: 0.64, y: 0.53))
            }
            context.stroke(sparkles.applying(unit), with: .color(BrushColor.palette[3].color), style: style)

            let underline = Path { path in
                path.move(to: CGPoint(x: 0.33, y: 0.87))
                path.addQuadCurve(to: CGPoint(x: 0.67, y: 0.86), control: CGPoint(x: 0.52, y: 0.80))
            }
            context.stroke(underline.applying(unit), with: .color(BrushColor.palette[8].color), style: style)
        }
        .allowsHitTesting(false)
    }
}
