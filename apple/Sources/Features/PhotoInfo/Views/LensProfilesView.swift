import SwiftUI
import UniformTypeIdentifiers
#if os(macOS)
import AppKit
#endif

struct LensProfilesView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var model: LensWorkspaceDraft
    @State private var queuedEditor: LensProfileDraft?
    @State private var confirmEditorReplacement = false
    @State private var confirmDiscard = false
    @State private var saveFailed = false
    @State private var showingImport = false
    @State private var exporting = false
    @State private var exportDocument: LensProfileFileDocument?
    @State private var exportName = "Camera.json"
    @State private var transferMessage: String?
    @State private var transferStatus: String?
    @State private var copiedDevice: String?
    @State private var expandedDevices = Set<String>()
    @State private var inventory: LensCameraInventory?
    @State private var scanning = false
    @State private var bindingProfile: LensProfile?
    @State private var departing: [UUID: DepartingLens] = [:]
    @State private var nameGeometry = LensNameGeometry()
    @State private var nameMotion: LensNameMotion?
    @State private var nameProgress: CGFloat = 0
    @AccessibilityFocusState private var focusedLensRow: UUID?
    private struct DepartingLens {
        let profile: LensProfile
        let index: Int
        let deadline: ContinuousClock.Instant
    }
    private let hardwareDevice = LensCameraInventory.localHardwareDevice
    private let store: LensProfileStore
    private let embedded: Bool

    init(store: LensProfileStore, workspace: LensWorkspaceDraft? = nil, embedded: Bool = false) {
        self.store = store; self.embedded = embedded
        _model = State(initialValue: workspace ?? LensWorkspaceDraft(profiles: store.profiles))
    }

    private var draft: [LensProfile] { get { model.profiles } nonmutating set { model.profiles = newValue } }
    private var initial: [LensProfile] { get { model.initial } nonmutating set { model.initial = newValue } }
    private var editor: LensEditingSession? { get { model.editor } nonmutating set { model.editor = newValue } }

    private var hasChanges: Bool { draft != initial }
    private var hasPendingChanges: Bool { hasChanges || editor?.hasChanges == true }
    private var groupAnimation: Animation? {
        if reduceMotion { return nil }
#if os(macOS)
        return .easeInOut(duration: Double(PhotoMotionTokens.containerMillis) / 1500)
#else
        return .easeInOut(duration: Double(PhotoMotionTokens.containerMillis) / 1000)
#endif
    }
    private var deviceGroups: [LensBindings.DeviceGroup] {
        var displayed = draft
        for item in departing.values.sorted(by: { $0.index < $1.index }) where !displayed.contains(where: { $0.id == item.profile.id }) {
            displayed.insert(item.profile, at: min(item.index, displayed.count))
        }
        return LensBindings.groups(displayed, hardwareDevice: hardwareDevice, aliases: inventory?.aliases ?? [])
    }

    var body: some View {
        Group {
            if embedded { page }
            else { NavigationStack { page } }
        }
        .interactiveDismissDisabled(hasPendingChanges)
    }

    private var page: some View {
        GeometryReader { geometry in
            let split = geometry.size.width >= 820
            let pageTitle: LocalizedStringKey = if let editor, !split {
                editor.initial.isNew ? "lens.add" : "lens.edit"
            } else { "lens.profiles.title" }
            ZStack {
                HStack(spacing: 0) {
                    profileList
                            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { nameGeometry.list = $0 }
                            .frame(width: split && editor != nil ? min(360, geometry.size.width * 0.4) : nil)
#if os(macOS)
                            .frame(maxWidth: (!split || editor == nil) && embedded ? 620 : nil)
#endif
                    if let editor, split {
                        Divider()
                        editorView(editor, inline: true)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .opacity(!split && editor != nil ? 0 : 1)
                .disabled(!split && editor != nil)
                .accessibilityHidden(!split && editor != nil)
                if let editor, !split {
                    editorView(editor, inline: false)
                }
            }
            .overlay { nameOverlay }
#if os(macOS)
            .navigationTitle(embedded ? LocalizedStringKey("settings.title") : pageTitle)
#else
            .navigationTitle(pageTitle)
#endif
            .toolbar {
                if editor == nil || split {
                    if !embedded {
                        ToolbarItem(placement: .cancellationAction) {
                            Button(hasPendingChanges ? "cancel" : "done") {
                                if hasPendingChanges { confirmDiscard = true } else { dismiss() }
                            }.keyboardShortcut(.cancelAction)
                        }
                    }
                    ToolbarItemGroup(placement: .primaryAction) {
                        Button("lens.add", systemImage: "plus") { requestEditor(LensProfileDraft()) }
                            .disabled(draft.count >= 64)
                        Menu {
                            Button("lens.hardware.scan", systemImage: "camera") { Task { await scanCameras() } }
                                .disabled(scanning || editor != nil)
                            if embedded && hasPendingChanges {
                                Button("lens.discard", systemImage: "arrow.uturn.backward", role: .destructive) { confirmDiscard = true }
                            }
                        } label: {
                            Label("card.more", systemImage: "ellipsis").labelStyle(.iconOnly)
                        }
                        .menuIndicator(.hidden).buttonBorderShape(.circle)
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("lens.save", action: save)
                            .disabled(!hasChanges || scanning || editor?.hasChanges == true || LensBindings.hasDuplicates(draft))
                            .keyboardShortcut("s", modifiers: .command)
                    }
                }
            }
        }
        .onGeometryChange(for: CGSize.self) { $0.size } action: { size in
            if nameGeometry.workspace != size { nameMotion = nil }
            nameGeometry.workspace = size
        }
        .task(id: nameMotion?.id) {
            guard let request = nameMotion?.id else { return }
            if nameMotion?.returning == true {
                await Task.yield()
                if nameMotion?.id == request { animateName(request, to: 0) }
                return
            }
            do { try await Task.sleep(for: .milliseconds(180)) } catch { return }
            if nameMotion?.id == request, nameMotion?.destination == nil { nameMotion = nil }
        }
        .task { await scanCameras() }
        .task(id: Set(departing.keys)) {
            guard let deadline = departing.values.map(\.deadline).min() else { return }
            do { try await ContinuousClock().sleep(until: deadline) } catch { return }
            departing = departing.filter { $0.value.deadline > .now }
        }
        .onChange(of: draft) { _, _ in copiedDevice = nil }
        .confirmationDialog("lens.discard.title", isPresented: $confirmDiscard, titleVisibility: .visible) {
            Button("lens.discard", role: .destructive) {
                departing = [:]; draft = initial; editor = nil
                if !embedded { dismiss() }
            }
            Button("lens.keepEditing", role: .cancel) { }
        } message: { Text("lens.discard.message") }
        .confirmationDialog("lens.discard.title", isPresented: $confirmEditorReplacement, titleVisibility: .visible) {
            Button("lens.discard", role: .destructive) {
                if let queuedEditor { openEditor(queuedEditor) }
                queuedEditor = nil
            }
            Button("lens.keepEditing", role: .cancel) { queuedEditor = nil }
        } message: { Text("lens.editor.discard.message") }
        .alert("lens.save.failed", isPresented: $saveFailed) { Button("done", role: .cancel) { } }
        .sheet(isPresented: $showingImport) {
            LensImportView(profiles: draft, apply: apply)
        }
        .sheet(item: $bindingProfile) { profile in
            LensHardwareBindingView(profile: profile, profiles: draft, hardware: inventory?.lenses ?? [], hardwareDevice: hardwareDevice) { cameraID in
                do {
                    if let cameraID {
                        draft = try LensBindings.bind(draft, profileID: profile.id, cameraID: cameraID,
                            hardware: inventory?.lenses ?? [], hardwareDevice: hardwareDevice)
                    } else {
                        draft = draft.map { value in
                            var value = value
                            if value.id == profile.id { value.cameraID = nil; value.hardwareDevice = nil }
                            return value
                        }
                    }
                } catch { transferMessage = String.localized("lens.hardware.invalid") }
            }
            .presentationSizing(.form)
        }
        .fileExporter(isPresented: $exporting, document: exportDocument, contentType: .json, defaultFilename: exportName) { result in
            if case .success = result { transferStatus = String.localized("lens.file.exported") }
            else if case .failure(let error) = result, (error as NSError).code != NSUserCancelledError {
                transferMessage = String.localized("lens.file.export.failed")
            }
        }
        .alert("lens.profiles.title", isPresented: Binding(get: { transferMessage != nil }, set: { if !$0 { transferMessage = nil } })) {
            Button("done", role: .cancel) { transferMessage = nil }
        } message: { Text(transferMessage ?? "") }
    }

    private var profileList: some View {
        Form {
            Section {
                PhotoPageIntro(title: "lens.profiles.title", description: "lens.profiles.description", symbol: "camera.aperture")
            }
            Section {
                Button("lens.import.configuration", systemImage: "square.and.arrow.down") { showingImport = true }
                    .photoActionStyle(.secondary)
                    .disabled(editor?.hasChanges == true)
                if hasChanges {
                    Label("lens.list.unsaved", systemImage: "pencil.circle")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                if scanning { ProgressView("lens.hardware.scanning") }
                if let transferStatus {
                    Label(transferStatus, systemImage: "checkmark").font(.footnote).foregroundStyle(.secondary)
                }
            } footer: { Text("lens.profiles.footer") }
            if draft.isEmpty && departing.isEmpty {
                Section {
                    VStack(alignment: .leading, spacing: 12) {
                        Label("lens.empty.title", systemImage: "camera.aperture").font(.headline)
                        Text("lens.empty.description").foregroundStyle(.secondary)
                        Button("lens.add", systemImage: "plus") { requestEditor(LensProfileDraft()) }
                            .photoActionStyle(.primary)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.vertical, 8)
                }
            }
            ForEach(deviceGroups) { group in
                Section {
                    DisclosureGroup(isExpanded: Binding(get: { expandedDevices.contains(group.id) }, set: { expanded in
                        withAnimation(groupAnimation) {
                            if expanded { expandedDevices.insert(group.id) } else { expandedDevices.remove(group.id) }
                        }
                    })) {
                        if LensProfile.normalize(group.device) != group.id {
                            Text(group.exifModel).font(.subheadline).foregroundStyle(.secondary)
                        }
                        Menu("lens.device.actions", systemImage: "ellipsis") {
                            Button("lens.device.addLens", systemImage: "plus") { addLens(to: group) }
                                .disabled(draft.count >= 64)
                            Divider()
                            Button("lens.clipboard.copy", systemImage: "doc.on.doc") { copyModel(group.id) }
                            Button("lens.file.export", systemImage: "square.and.arrow.up") { exportModel(group.id) }
                            if !group.isCurrent {
                                Divider()
                                Button("lens.hardware.thisDevice", systemImage: "checkmark.circle") {
                                    withAnimation(groupAnimation) {
                                        draft = draft.map { value in
                                            var value = value
                                            if value.acceptsExif(group.exifModel) { value.hardwareModel = hardwareDevice; value.hardwareDevice = nil }
                                            return value
                                        }
                                        reconcile()
                                    }
                                }.disabled(hardwareDevice.isEmpty)
                            }
                        }
                        .disabled(editor?.hasChanges == true)
                        if copiedDevice == group.device {
                            Label(String(format: String.localized("lens.clipboard.copied"), group.device), systemImage: "checkmark")
                                .font(.footnote).foregroundStyle(.secondary)
                        }
                        ForEach(group.profiles) { profile in
                            DissolvingRow(removed: !draft.contains(where: { $0.id == profile.id }),
                                onFinished: {
                                    withAnimation(reduceMotion ? nil : .smooth(duration: 0.18)) {
                                        departing[profile.id] = nil
                                    }
                                }) { lensRow(profile) }
                                .transition(.opacity)
                        }
                            .onDelete { offsets in
                                let ids = Set(offsets.compactMap { group.profiles.indices.contains($0) ? group.profiles[$0].id : nil })
                                if let editor, ids.contains(editor.id) { self.editor = nil }
                                for profile in group.profiles where ids.contains(profile.id) { remove(profile) }
                            }
                            .deleteDisabled(editor != nil)
                    } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(group.device).font(.headline).foregroundStyle(.primary)
                            if group.isCurrent {
                                Label("lens.group.current", systemImage: "checkmark.circle.fill")
                                    .font(.subheadline).foregroundStyle(.tint)
                            }
                            Text(group.profiles.count == 1 ? String.localized("lens.group.one")
                                : String(format: String.localized("lens.group.count"), group.profiles.count))
                                .font(.footnote).foregroundStyle(.secondary)
                        }.fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
        }
        .photoPageForm()
    }

    private func editorView(_ session: LensEditingSession, inline: Bool) -> some View {
        LensProfileEditor(session: session, inline: inline, nameInMotion: nameMotion?.profileID == session.id,
                          nameFrame: { recordNameField($0, for: session.id, inline: inline) }, apply: { profile in
            withAnimation(groupAnimation) {
                model.apply(profile)
                expandedDevices.insert(LensProfile.normalize(profile.exifModel))
                reconcile()
            }
        }, close: { closeEditor(session) })
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { bounds in
                nameGeometry.editor = bounds
                startNameMotion(inline: inline)
            }
    }

    private func requestEditor(_ value: LensProfileDraft) {
        guard editor?.id != value.id else { return }
        if editor?.hasChanges == true { queuedEditor = value; confirmEditorReplacement = true }
        else { openEditor(value) }
    }

    private func visibleNameFrame(_ id: UUID) -> CGRect? {
        guard let frame = nameGeometry.rows[id], !frame.isEmpty, nameGeometry.list.contains(frame) else { return nil }
        return frame
    }

    private func openEditor(_ value: LensProfileDraft) {
        if !reduceMotion, editor == nil, var current = nameMotion, current.profileID == value.id,
           current.name == value.name, current.destination != nil {
            current.returning = false
            nameMotion = current
            editor = LensEditingSession(draft: value)
            animateName(current.id, to: 1)
            return
        }
        nameMotion = nil
        nameGeometry.field = nil
        nameGeometry.editor = .null
        if !reduceMotion, !value.isNew, let origin = visibleNameFrame(value.id) {
            nameProgress = 0
            nameMotion = LensNameMotion(profileID: value.id, name: value.name, origin: origin, wide: nameGeometry.workspace.width >= 820)
        }
        editor = LensEditingSession(draft: value)
    }

    private func closeEditor(_ session: LensEditingSession) {
        guard editor?.id == session.id else { return }
        let row = draft.first { $0.id == session.id }
        let stable = row?.name == session.draft.name && row?.device == session.initial.device
            && row?.exifModel == session.initial.exifModel && !reduceMotion
        if stable, let origin = visibleNameFrame(session.id), let field = nameGeometry.field,
           !field.isEmpty, nameGeometry.editor.contains(field), origin.width <= field.width,
           origin.height < field.height * 1.45 {
            if let current = nameMotion, current.profileID == session.id, current.destination != nil {
                animateName(current.id, to: 0)
            } else {
                let wide = nameGeometry.workspace.width >= 820
                nameProgress = 1
                nameMotion = LensNameMotion(profileID: session.id, name: session.draft.name, origin: origin, wide: wide,
                                            destination: field, detailBounds: wide ? nameGeometry.editor : nil, returning: true)
            }
        } else {
            nameMotion = nil
        }
        editor = nil
        focusedLensRow = row?.id
    }

    private func recordNameField(_ frame: CGRect, for id: UUID, inline: Bool) {
        guard editor?.id == id else { return }
        nameGeometry.field = frame
        startNameMotion(inline: inline)
    }

    private func startNameMotion(inline: Bool) {
        guard var motion = nameMotion, motion.profileID == editor?.id, motion.destination == nil,
              let frame = nameGeometry.field, !frame.isEmpty, nameGeometry.editor.contains(frame) else { return }
        guard motion.origin.width <= frame.width, motion.origin.height < frame.height * 1.45 else {
            nameMotion = nil
            return
        }
        motion.destination = frame
        motion.detailBounds = inline ? nameGeometry.editor : nil
        nameMotion = motion
        animateName(motion.id, to: 1)
    }

    private func animateName(_ request: UUID, to progress: CGFloat) {
#if os(macOS)
        let duration = NSApp.currentEvent?.type == .keyDown ? 0.24 : 0.30
#else
        let duration = 0.45
#endif
        withAnimation(.timingCurve(0.32, 0.72, 0, 1, duration: duration), completionCriteria: .removed) {
            nameProgress = progress
        } completion: {
            if nameMotion?.id == request, nameProgress == progress { nameMotion = nil }
        }
    }

    private var nameOverlay: some View {
        GeometryReader { geometry in
            if let motion = nameMotion, let destination = motion.destination ?? (motion.wide ? nil : motion.origin) {
                let workspace = geometry.frame(in: .global)
                let shell = motion.detailBounds ?? workspace
                let anchor = motion.wide ? CGPoint(x: shell.minX, y: min(max(motion.origin.midY, shell.minY), shell.maxY))
                    : CGPoint(x: motion.origin.maxX, y: motion.origin.midY)
                Text(verbatim: motion.name)
                    .font(.body.weight(nameProgress < 0.5 ? .semibold : .regular))
                    .fixedSize(horizontal: true, vertical: false)
                    .padding(.trailing, 2)
                    .frame(width: max(motion.origin.width, destination.width), alignment: .trailing)
                    .offset(x: anchor.x - max(motion.origin.width, destination.width) - workspace.minX,
                            y: anchor.y - motion.origin.height / 2 - workspace.minY)
                    .offset(x: (destination.maxX - anchor.x) * nameProgress,
                            y: (destination.midY - anchor.y) * nameProgress)
            }
        }
        .mask {
            GeometryReader { geometry in
                let workspace = geometry.frame(in: .global)
                let shell = nameMotion?.detailBounds ?? workspace
                Rectangle().frame(width: shell.width, height: shell.height)
                    .offset(x: shell.minX - workspace.minX, y: shell.minY - workspace.minY)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func addLens(to group: LensBindings.DeviceGroup) {
        var value = LensProfileDraft()
        value.device = group.device
        value.exifModel = group.exifModel
        value.hardwareModel = group.profiles.first?.hardwareDevice ?? group.profiles.first?.hardwareModel
        requestEditor(value)
    }

    private func equivalentRange(_ profile: LensProfile) -> String {
        let low = profile.equivalentMin.formatted(.number.precision(.fractionLength(0...2)))
        let high = profile.equivalentMax.formatted(.number.precision(.fractionLength(0...2)))
        return profile.equivalentMin == profile.equivalentMax ? "\(low) mm" : "\(low)-\(high) mm"
    }

    private func lensRow(_ profile: LensProfile) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                Button { requestEditor(LensProfileDraft(profile: profile)) } label: {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 5) {
                            Text(profile.name).font(.headline).foregroundStyle(.primary)
                                .opacity(nameMotion?.profileID == profile.id && nameMotion?.wide == false ? 0 : 1)
                                .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { nameGeometry.rows[profile.id] = $0 }
                            Text(equivalentRange(profile)).font(.subheadline).monospacedDigit().foregroundStyle(.secondary)
                        }
                        .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 8)
                        Image(systemName: "chevron.forward").font(.caption).foregroundStyle(.tertiary).accessibilityHidden(true)
                    }.contentShape(.rect)
                }.buttonStyle(.plain)
                    .accessibilityFocused($focusedLensRow, equals: profile.id)
                Menu {
                    Button("lens.edit", systemImage: "pencil") { requestEditor(LensProfileDraft(profile: profile)) }
                    Button("lens.hardware.bind", systemImage: "link") { bindingProfile = profile }
                        .disabled(scanning || editor != nil)
                    Button("lens.delete", systemImage: "trash", role: .destructive) { remove(profile) }
                        .disabled(editor != nil)
                } label: {
                    Label("lens.row.actions", systemImage: "ellipsis")
                        .labelStyle(.iconOnly)
                        .modifier(PhotoActionForeground())
                }
                .menuIndicator(.hidden).buttonBorderShape(.circle)
            }
            if let id = profile.cameraID, !id.isEmpty {
                Text(String(format: String.localized(profile.hardwareDevice == hardwareDevice ? "lens.hardware.bound" : "lens.hardware.hint"), id))
                    .font(.footnote).foregroundStyle(.secondary).textSelection(.enabled)
            }
        }
        .contextMenu {
            Button("lens.edit", systemImage: "pencil") { requestEditor(LensProfileDraft(profile: profile)) }
            Button("lens.delete", systemImage: "trash", role: .destructive) { remove(profile) }.disabled(editor != nil)
        }
        .swipeActions { Button("lens.delete", systemImage: "trash", role: .destructive) { remove(profile) }.disabled(editor != nil) }
        .onDisappear { nameGeometry.rows[profile.id] = nil }
    }

    private func remove(_ profile: LensProfile) {
        guard let index = draft.firstIndex(where: { $0.id == profile.id }), editor == nil else { return }
        if !reduceMotion {
            if departing.count >= 3, let oldest = departing.min(by: { $0.value.deadline < $1.value.deadline })?.key {
                departing[oldest] = nil
            }
            departing[profile.id] = DepartingLens(profile: profile, index: index,
                deadline: .now.advanced(by: TelegramDustView.lifetime + .milliseconds(120)))
        }
        draft.removeAll { $0.id == profile.id }
    }

    private func save() {
        do {
            try store.save(draft); initial = draft
            transferStatus = String.localized("lens.save.complete")
            if !embedded { dismiss() }
        }
        catch { saveFailed = true }
    }

    private func exportModel(_ model: String) {
        do {
            let file = try LensProfileFile(profiles: draft.filter { $0.acceptsExif(model) })
            exportDocument = try LensProfileFileDocument(file); exportName = file.filename; exporting = true
        } catch { transferMessage = String.localized("lens.file.invalid") }
    }

    private func copyModel(_ model: String) {
        do {
            let file = try LensProfileFile(profiles: draft.filter { $0.acceptsExif(model) })
            guard let text = String(data: try file.encoded(), encoding: .utf8) else { throw LensProfileFileError.invalid }
#if os(macOS)
            NSPasteboard.general.clearContents()
            guard NSPasteboard.general.setString(text, forType: .string) else { throw LensProfileFileError.invalid }
#else
            UIPasteboard.general.string = text
#endif
            copiedDevice = file.device
        } catch { transferMessage = String.localized("lens.clipboard.copy.failed") }
    }

    private func apply(_ file: LensProfileFile) {
        do {
            try withAnimation(groupAnimation) {
                try model.importConfiguration(file)
                reconcile()
                expandedDevices.insert(LensProfile.normalize(file.exifModel))
            }
            showingImport = false
            transferStatus = String.localized("lens.file.imported")
        }
        catch { transferMessage = String.localized("lens.file.invalid") }
    }

    private func reconcile() {
        guard let inventory, !hardwareDevice.isEmpty else { return }
        draft = LensBindings.reconcile(draft, hardware: inventory.lenses, hardwareDevice: hardwareDevice, aliases: inventory.aliases)
    }

    private func scanCameras() async {
        scanning = true
        let result = await Task.detached(priority: .utility) { LensCameraInventory.scan() }.value
        guard !Task.isCancelled else { scanning = false; return }
        inventory = result; scanning = false
        reconcile()
    }
}

@MainActor private final class LensNameGeometry {
    var workspace: CGSize = .zero
    var list: CGRect = .null
    var editor: CGRect = .null
    var field: CGRect?
    var rows: [UUID: CGRect] = [:]
}

private struct LensNameMotion: Identifiable {
    let id = UUID()
    let profileID: UUID
    let name: String
    let origin: CGRect
    let wide: Bool
    var destination: CGRect?
    var detailBounds: CGRect?
    var returning = false
}
