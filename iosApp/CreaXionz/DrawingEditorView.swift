//
//  DrawingEditorView.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import PhotosUI
import SwiftUI

struct DrawingEditorView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.displayScale) private var displayScale
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.scenePhase) private var scenePhase
    @ScaledMetric(relativeTo: .title3) private var titlePointSize = 20.0
    @AccessibilityFocusState private var guideFocused: Bool
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var headerHeight: CGFloat = 0
    @State private var dockHeight: CGFloat = 0
    @State private var hiddenHeaderHeight: CGFloat = 44
    @State private var isNavigating = false
    @State private var viewportRequest: CanvasViewportRequest?
    @State private var viewportRequestID = 0
    @State private var viewportStatus = CanvasViewportStatus(magnification: 1, isAtFit: true)
    @State private var showsClearConfirmation = false
    @State private var showsExporter = false
    @State private var showsGuide = false
    @State private var pickedColor = Color.black
    @State private var animatingWordmark = false
    @State private var hidesTools = false
    let viewModel: DrawingEditorViewModel
    @Binding var presentedWordmark: Bool

    private var theme: EditorTheme { EditorTheme(isDark: colorScheme == .dark) }
    private let canvasShape = RoundedRectangle(cornerRadius: 22)

    var body: some View {
        ZStack {
            drawingCanvas
            VStack(spacing: 0) {
                if !hidesTools {
                    header
                        .padding(.horizontal, 8)
                        .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 22))
                        .transition(.editorHeader)
                        .onGeometryChange(for: CGFloat.self, of: { $0.size.height }) { headerHeight = $0 }
                }

                Spacer(minLength: 0)

                if !hidesTools {
                    toolDock
                        .transition(.editorDock)
                        .onGeometryChange(for: CGFloat.self, of: { $0.size.height }) { dockHeight = $0 }
                }
            }

            if hidesTools {
                VStack {
                    HStack {
                        Spacer()
                        Button {
                            setToolsHidden(false)
                        } label: {
                            Label("Show tools", systemImage: "slider.horizontal.3")
                                .font(.subheadline.weight(.semibold))
                                .padding(.horizontal, 14)
                                .frame(minHeight: 44)
                                .background(.regularMaterial, in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Show drawing tools")
                        .onGeometryChange(for: CGFloat.self, of: { $0.size.height }) { hiddenHeaderHeight = $0 }
                    }
                    Spacer()
                }
                .padding(8)
                .transition(.editorHeader)
            }
        }
        .foregroundStyle(theme.ink)
        .padding(.horizontal, 12)
        .padding(.bottom, 6)
        .background(theme.surround.ignoresSafeArea())
        .onAppear { pickedColor = viewModel.state.selectedColor.color }
        .overlayPreferenceValue(WordmarkBounds.self, alignment: .topLeading) { anchor in
            GeometryReader { proxy in
                if let anchor {
                    let destination = proxy[anchor]
                    if showWordmarkEntrance {
                        if destination.width * WordmarkEntrance.startingScale <= proxy.size.width
                            && destination.height < titlePointSize * 1.5 {
                            WordmarkEntrance(destination: destination, viewport: proxy.size, backdrop: theme.surround) {
                                guard !presentedWordmark else { return false }
                                animatingWordmark = true
                                presentedWordmark = true
                                return true
                            } onFinish: {
                                finishWordmarkEntrance()
                            }
                            .onChange(of: destination) { _, _ in finishWordmarkEntrance() }
                            .onChange(of: proxy.size) { _, _ in finishWordmarkEntrance() }
                        } else {
                            EditorWordmark()
                                .frame(width: destination.width, height: destination.height)
                                .position(x: destination.midX, y: destination.midY)
                                .onAppear(perform: finishWordmarkEntrance)
                        }
                    } else if !presentedWordmark {
                        Color.clear.onAppear(perform: finishWordmarkEntrance)
                    }
                }
            }
            .foregroundStyle(theme.ink)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
        .onChange(of: scenePhase) { _, phase in
            if phase != .active && animatingWordmark { finishWordmarkEntrance() }
        }
        .onChange(of: reduceMotion) { _, reduced in
            if reduced { finishWordmarkEntrance() }
        }
        .onChange(of: selectedPhoto) { _, item in
            guard let item else { return }
            viewModel.loadBackground(item)
            selectedPhoto = nil
        }
        .onChange(of: viewModel.state.tool) { _, _ in isNavigating = false }
        .onChange(of: pickedColor) { _, color in
            isNavigating = false
            viewModel.selectPickedColor(UIColor(color).cgColor)
        }
        .onChange(of: viewModel.state.export != nil) { _, hasExport in
            showsExporter = hasExport
        }
        .sheet(isPresented: $showsGuide, onDismiss: { guideFocused = true }) {
            EditorGuide(theme: theme)
        }
        .confirmationDialog(
            "Clear canvas",
            isPresented: $showsClearConfirmation,
            titleVisibility: .visible
        ) {
            Button("Clear", role: .destructive, action: viewModel.clear)
        } message: {
            Text("Remove every stroke from this drawing?")
        }
        .confirmationDialog(
            "Fill the background",
            isPresented: Binding(
                get: { viewModel.state.pendingBackgroundFill != nil },
                set: { if !$0 { viewModel.cancelBackgroundFill() } }
            ),
            titleVisibility: .visible
        ) {
            Button("Replace photo") { viewModel.completeBackgroundFill(replacingPhoto: true) }
            Button("Keep photo") { viewModel.completeBackgroundFill(replacingPhoto: false) }
            Button("Cancel", role: .cancel, action: viewModel.cancelBackgroundFill)
        } message: {
            Text("Choose whether the new color replaces the photo or stays behind it.")
        }
        .fileExporter(
            isPresented: $showsExporter,
            document: viewModel.state.export?.document,
            contentTypes: [.png],
            defaultFilename: viewModel.state.export?.filename,
            onCompletion: viewModel.finishExport,
            onCancellation: viewModel.cancelExport
        )
        .alert(
            presentingNotice?.title ?? "",
            isPresented: Binding(
                get: { presentingNotice != nil },
                set: { if !$0 { viewModel.dismissNotice() } }
            )
        ) {
            Button("OK", role: .cancel, action: viewModel.dismissNotice)
        }
    }

    private var presentingNotice: EditorNotice? { viewModel.state.notice }

    private var showWordmarkEntrance: Bool {
        (!presentedWordmark || animatingWordmark) && !reduceMotion
            && !dynamicTypeSize.isAccessibilitySize && !UIAccessibility.isVoiceOverRunning
    }

    private func finishWordmarkEntrance() {
        animatingWordmark = false
        presentedWordmark = true
    }

    private func setToolsHidden(_ hidden: Bool) {
        withAnimation(reduceMotion ? nil : .editorChrome) {
            hidesTools = hidden
        }
    }

    private var header: some View {
        let photoIcon = EditorToolIcon(
            symbol: "photo",
            tint: theme.onBrand,
            background: theme.brand,
            isBusy: viewModel.state.isLoadingPhoto
        )

        return HStack(spacing: 6) {
            EditorWordmark()
                .foregroundStyle(showWordmarkEntrance ? Color.clear : theme.ink)
                .accessibilityAddTraits(.isHeader)
                .layoutPriority(1)
                .anchorPreference(key: WordmarkBounds.self, value: .bounds) { $0 }

            Spacer(minLength: 0)

            Button {
                setToolsHidden(true)
            } label: {
                toolIcon("arrow.up.left.and.arrow.down.right")
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Hide drawing tools")

            ShareLink(
                item: viewModel.drawingToShare(),
                preview: SharePreview("CreaXionz Drawing")
            ) {
                toolIcon("square.and.arrow.up")
            }
            .buttonStyle(.plain)
            .disabled(viewModel.state.isPreparingExport || viewModel.state.document == nil)
            .accessibilityLabel("Share drawing")

            Button {
                viewModel.prepareExport()
            } label: {
                toolIcon("square.and.arrow.down", isBusy: viewModel.state.isPreparingExport)
            }
            .buttonStyle(.plain)
            .disabled(viewModel.state.isPreparingExport || viewModel.state.document == nil)
            .accessibilityLabel("Save PNG")
            .accessibilityValue(viewModel.state.isPreparingExport ? Text("Preparing PNG") : Text(""))

            PhotosPicker(selection: $selectedPhoto, matching: .images) {
                photoIcon
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Add background photo")
            .accessibilityValue(viewModel.state.isLoadingPhoto ? Text("Opening photo") : Text(""))
        }
    }

    private var drawingCanvas: some View {
        DrawingSurface(
            canvas: viewModel.state.canvas,
            tool: viewModel.state.tool,
            documentSize: viewModel.state.document?.size ?? .zero,
            isNavigating: isNavigating,
            obscuredInsets: UIEdgeInsets(
                top: hidesTools ? hiddenHeaderHeight + 16 : headerHeight + 8,
                left: 8, bottom: hidesTools ? 8 : dockHeight + 8, right: 8
            ),
            viewportRequest: viewportRequest,
            onViewportChange: { viewportStatus = $0 },
            onBegin: viewModel.beginStroke,
            onMove: viewModel.moveStroke,
            onEnd: viewModel.endStroke,
            onCancel: viewModel.cancelStroke
        )
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipShape(canvasShape)
        .overlay { canvasShape.strokeBorder(theme.border).allowsHitTesting(false) }
        .onGeometryChange(for: CGSize.self, of: \.size) { size in
            viewModel.configureDocumentIfNeeded(size: size, scale: displayScale)
        }
    }

    private var toolDock: some View {
        VStack(spacing: 4) {
            HStack(spacing: 4) {
                ScrollView(.horizontal) {
                    HStack(spacing: 0) {
                        ForEach(BrushColor.palette) { color in
                            paletteButton(color)
                        }
                        ForEach(viewModel.state.savedColors) { color in
                            paletteButton(color)
                                .contextMenu {
                                    Button("Remove saved color", role: .destructive) {
                                        viewModel.removeColor(color)
                                    }
                                }
                        }
                    }
                    .frame(minWidth: 0, maxWidth: .infinity, alignment: .leading)
                }
                .scrollIndicators(.hidden)
                .accessibilityElement(children: .contain)
                .accessibilityLabel("Colors")

                ColorPicker(selection: $pickedColor, supportsOpacity: false) {
                    Image(systemName: "circle.hexagongrid.fill")
                        .font(.system(size: 22))
                        .frame(width: 44, height: 44)
                }
                .accessibilityLabel("Color wheel")

                if !BrushColor.palette.contains(viewModel.state.selectedColor)
                    && !viewModel.state.savedColors.contains(viewModel.state.selectedColor) {
                    Button {
                        viewModel.saveColor(viewModel.state.selectedColor)
                    } label: {
                        Image(systemName: "plus.circle.fill")
                            .font(.system(size: 22))
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel("Save selected color")
                }

                if viewModel.state.canvas.background != nil {
                    Button(action: viewModel.removeBackground) {
                        Text("Remove photo")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.ink)
                            .padding(.horizontal, 10)
                            .frame(minHeight: 44)
                            .background(theme.tool, in: Capsule())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Remove background photo")
                }
            }

            HStack(spacing: 6) {
                Toggle("Blend", isOn: Binding(
                    get: { viewModel.state.blendsColors },
                    set: viewModel.setColorBlending
                ))
                .toggleStyle(.button)
                .font(.caption.weight(.semibold))
                .accessibilityLabel("Blend colors")
                .frame(minWidth: 72)
                .frame(minHeight: 44)
                Menu {
                    ForEach(BrushSize.allCases) { size in
                        Button {
                            isNavigating = false
                            viewModel.selectBrushSize(size)
                        } label: {
                            if size == viewModel.state.brushSize {
                                Label(size.title, systemImage: "checkmark")
                            } else {
                                Text(size.title)
                            }
                        }
                    }
                } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "paintbrush.pointed")
                            .font(.system(size: 17, weight: .semibold))
                        Circle()
                            .fill(theme.ink)
                            .frame(
                                width: brushPreviewDiameter,
                                height: brushPreviewDiameter
                            )
                            .animation(reduceMotion ? nil : .brushPreviewResize, value: brushPreviewDiameter)
                    }
                    .padding(.horizontal, 12)
                    .frame(minWidth: 44, minHeight: 44)
                    .background(theme.tool, in: Capsule())
                }
                .accessibilityLabel("Brush size")
                .accessibilityValue(Text(viewModel.state.brushSize.title))

                Button {
                    showsGuide = true
                } label: {
                    toolIcon("questionmark.circle")
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Drawing guide")
                .accessibilityFocused($guideFocused)

                Spacer(minLength: 0)

                historyButton("Undo", symbol: "arrow.uturn.backward", enabled: viewModel.state.canUndo) {
                    viewModel.undo()
                }
                historyButton("Redo", symbol: "arrow.uturn.forward", enabled: viewModel.state.canRedo) {
                    viewModel.redo()
                }
                historyButton("Clear canvas", symbol: "trash", enabled: viewModel.state.canUndo, tint: theme.danger) {
                    showsClearConfirmation = true
                }
            }

            HStack(spacing: 8) {
                Picker("Drawing tool", selection: Binding(
                    get: { viewModel.state.tool },
                    set: { tool in
                        isNavigating = false
                        viewModel.selectTool(tool)
                    }
                )) {
                    Label("Brush", systemImage: "paintbrush.pointed").tag(DrawingTool.brush)
                    Label("Eraser", systemImage: "eraser").tag(DrawingTool.eraser)
                    Label("Fill", systemImage: "paintpalette").tag(DrawingTool.fill)
                }
                .pickerStyle(.segmented)

                if viewModel.state.tool == .fill
                    && viewModel.state.canvas.backgroundColor != DrawingCanvasState.paperColor {
                    Button("Remove fill", action: viewModel.removeBackgroundFill)
                        .font(.caption.weight(.semibold))
                        .frame(minHeight: 44)
                        .accessibilityLabel("Remove background fill")
                }

                if viewModel.state.tool == .eraser {
                    Menu {
                        ForEach(EraserSize.allCases) { size in
                            Button {
                                viewModel.selectEraserSize(size)
                            } label: {
                                if size == viewModel.state.eraserSize {
                                    Label(size.title, systemImage: "checkmark")
                                } else {
                                    Text(size.title)
                                }
                            }
                        }
                    } label: {
                        Label("Size", systemImage: "eraser")
                            .font(.subheadline.weight(.semibold))
                            .frame(minWidth: 74, minHeight: 44)
                    }
                    .accessibilityLabel("Eraser size")
                    .accessibilityValue(Text(viewModel.state.eraserSize.title))
                }
            }
            viewportControls
        }
        .padding(8)
        .background(theme.dock, in: RoundedRectangle(cornerRadius: 22))
        .overlay { RoundedRectangle(cornerRadius: 22).strokeBorder(theme.border).allowsHitTesting(false) }
    }

    private var brushPreviewDiameter: CGFloat {
        4 + viewModel.state.brushSize.rawValue * 0.4
    }

    /// Sends discrete navigation requests; the UIKit viewport retains zoom and offset ownership.
    private func navigate(_ action: CanvasViewportRequest.Action) {
        viewportRequestID += 1
        viewportRequest = CanvasViewportRequest(id: viewportRequestID, action: action)
    }

    private var viewportControls: some View {
        HStack(spacing: 6) {
            Button {
                isNavigating.toggle()
                viewModel.cancelStroke()
            } label: {
                Label("Hand", systemImage: "hand.draw")
                    .font(.caption.weight(.semibold))
                    .padding(.horizontal, 10)
                    .frame(minHeight: 44)
                    .background(isNavigating ? theme.brand : theme.tool, in: Capsule())
                    .foregroundStyle(isNavigating ? theme.onBrand : theme.ink)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Hand tool")
            .accessibilityValue(isNavigating ? Text("On") : Text("Off"))
            .accessibilityHint("Drag to move around the magnified drawing.")

            Spacer(minLength: 0)
            Button { navigate(.zoomOut) } label: { toolIcon("minus.magnifyingglass") }
                .buttonStyle(.plain)
                .disabled(viewportStatus.magnification <= 1.001)
                .accessibilityLabel("Zoom out")
            Text("\(Int((viewportStatus.magnification * 100).rounded()))%")
                .font(.caption.monospacedDigit())
                .frame(minWidth: 44)
                .accessibilityLabel("Magnification")
                .accessibilityValue(Text("\(Int((viewportStatus.magnification * 100).rounded())) percent"))
            Button { navigate(.zoomIn) } label: { toolIcon("plus.magnifyingglass") }
                .buttonStyle(.plain)
                .disabled(viewportStatus.magnification >= 5.999)
                .accessibilityLabel("Zoom in")
            Button("Fit") { navigate(.fit) }
                .font(.caption.weight(.semibold))
                .frame(minWidth: 44, minHeight: 44)
                .background(theme.tool, in: Capsule())
                .buttonStyle(.plain)
                .accessibilityLabel("Fit entire drawing")
        }
        .disabled(viewModel.state.document == nil)
    }

    private func paletteButton(_ color: BrushColor) -> some View {
        let selected = color == viewModel.state.selectedColor

        return Button {
            isNavigating = false
            viewModel.selectColor(color)
            pickedColor = color.color
        } label: {
            Circle()
                .fill(color.color)
                .strokeBorder(.black.opacity(0.14), lineWidth: 1)
                .frame(width: 29, height: 29)
                .padding(4)
                .overlay {
                    Circle()
                        .strokeBorder(selected ? theme.ink : .clear, lineWidth: 2)
                        .animation(reduceMotion ? nil : .drawingToolSelection, value: selected)
                }
                .frame(width: 44, height: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(color.name))
        .accessibilityAddTraits(selected ? [.isSelected] : [])
    }

    private func historyButton(
        _ label: LocalizedStringKey,
        symbol: String,
        enabled: Bool,
        tint: Color? = nil,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            toolIcon(symbol, tint: tint)
                .opacity(enabled ? 1 : 0.48)
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(Text(label))
    }

    private func toolIcon(_ symbol: String, tint: Color? = nil, isBusy: Bool = false) -> EditorToolIcon {
        EditorToolIcon(symbol: symbol, tint: tint ?? theme.ink, background: theme.tool, isBusy: isBusy)
    }
}

private struct EditorToolIcon: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var showsProgress = false

    let symbol: String
    let tint: Color
    let background: Color
    let isBusy: Bool

    var body: some View {
        Group {
            if isBusy && showsProgress && !reduceMotion {
                ProgressView()
                    .controlSize(.small)
                    .tint(tint)
                    .accessibilityHidden(true)
            } else {
                Image(systemName: isBusy && showsProgress ? "ellipsis" : symbol)
                    .font(.system(size: 18, weight: .semibold))
            }
        }
        .foregroundStyle(tint)
        .frame(width: 44, height: 44)
        .background(background, in: Circle())
        .contentShape(Rectangle())
        .task(id: isBusy) {
            showsProgress = false
            guard isBusy else { return }
            do {
                try await Task.sleep(for: .milliseconds(200))
                showsProgress = true
            } catch {
                return
            }
        }
    }
}
