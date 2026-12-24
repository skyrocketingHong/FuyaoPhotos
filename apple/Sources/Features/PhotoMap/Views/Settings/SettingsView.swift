import SwiftUI

struct SettingsView: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var card = CardPreferences.shared
    @State private var workspacePreferences = WorkspacePreferences.shared
    @AppStorage(CardAppearance.storageKey) private var cardAppearance = CardAppearance.system.rawValue
    @AppStorage("defaultDisplayMode") private var defaultMode = MapDisplayMode.photo.rawValue
    @AppStorage("customStartYear") private var startYear = 0
    @AppStorage("defaultSelectedYear") private var selectedYear = 0
    @State private var selectedCategory: Category? = .general
    @State private var showLenses = false
    @State private var lensWorkspace: LensWorkspaceDraft?
    @State private var pendingCategory: Category?
    @State private var confirmCategoryChange = false
    @State private var lensDraftRevision = UUID()
    private let currentYear = Calendar.current.component(.year, from: Date())
    private var lensesDirty: Bool { lensWorkspace?.hasPendingChanges == true }

    private enum Category: Hashable, CaseIterable {
        case map, cards, saving, lenses, general

        var title: LocalizedStringKey {
            switch self {
            case .general: "workspace.header"
            case .cards: "tab.cards"
            case .saving: "settings.save.header"
            case .lenses: "lens.profiles.title"
            case .map: "tab.map"
            }
        }

        var description: LocalizedStringKey {
            switch self {
            case .general: "settings.category.workspace.description"
            case .cards: "settings.category.cards.description"
            case .saving: "settings.category.saving.description"
            case .lenses: "lens.profiles.description"
            case .map: "settings.category.map.description"
            }
        }

        var symbol: String {
            switch self {
            case .general: "square.grid.2x2"
            case .cards: "photo.badge.plus"
            case .saving: "square.and.arrow.down"
            case .lenses: "camera.aperture"
            case .map: "map"
            }
        }
    }
    private var version: String {
        let raw = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? ""
        let marketing = raw.replacingOccurrences(of: #"(?:\.0){1,2}$"#, with: "", options: .regularExpression)
        let build = Bundle.main.infoDictionary?["FuyaoBuildTrain"] as? String ?? ""
        return build.isEmpty ? marketing : "\(marketing) (\(build))"
    }

    var body: some View {
        GeometryReader { geometry in
            if usesSidebar(width: geometry.size.width) {
                NavigationSplitView {
                    VStack(spacing: 0) {
                        List(Category.allCases, id: \.self, selection: Binding(get: { selectedCategory }, set: selectCategory)) { category in
                            SettingsCategoryLabel(title: category.title, symbol: category.symbol).tag(category)
                        }
                        .listStyle(.sidebar)
#if os(macOS)
                        ScrollView {
                            SettingsSidebarAbout(version: version).padding(20)
                        }
                        .frame(maxHeight: 280)
#endif
                    }
                    .navigationTitle("settings.title")
                    .navigationSplitViewColumnWidth(min: 170, ideal: 190, max: 220)
                } detail: {
                    if selectedCategory == .lenses {
                        LensProfilesView(store: .shared, workspace: lensWorkspace, embedded: true)
                            .id(lensDraftRevision)
                    } else {
#if os(macOS)
                        categoryForm(selectedCategory ?? .general)
#else
                        categoryForm(selectedCategory ?? .general, includesAbout: true)
#endif
                    }
                }
                .navigationSplitViewStyle(.balanced)
            } else {
                NavigationStack {
                    Form {
                        settingsIntro
                        Section {
                            ForEach(Category.allCases, id: \.self) { category in
                                if category == .lenses {
                                    Button {
                                        if !lensesDirty { lensWorkspace = LensWorkspaceDraft(profiles: LensProfileStore.shared.profiles) }
                                        showLenses = true
                                    } label: {
                                        SettingsCategoryLabel(title: category.title, symbol: category.symbol)
                                    }
                                } else {
                                    NavigationLink(value: category) {
                                        SettingsCategoryLabel(title: category.title, symbol: category.symbol)
                                    }
                                }
                            }
                        }
                        aboutSettings
                    }
                    .photoPageForm()
#if os(iOS)
                    .toolbarVisibility(.hidden, for: .navigationBar)
#endif
                    .navigationDestination(for: Category.self) { category in
                        categoryForm(category)
#if os(iOS)
                            .navigationBarTitleDisplayMode(.inline)
                            .toolbarVisibility(.visible, for: .navigationBar)
#endif
                    }
                }
            }
        }
        .modifier(NativePresentationDefaults())
        .toggleStyle(NativeFormToggleStyle())
#if os(macOS)
        .background(SettingsWindowChrome())
#endif
        .sheet(isPresented: $showLenses) {
            LensProfilesView(store: .shared, workspace: lensWorkspace)
                .presentationSizing(.page)
                .presentationDetents([.large])
        }
        .confirmationDialog("lens.discard.title", isPresented: $confirmCategoryChange, titleVisibility: .visible) {
            Button("lens.discard", role: .destructive) {
                lensWorkspace = nil; lensDraftRevision = UUID()
                selectedCategory = pendingCategory ?? selectedCategory; pendingCategory = nil
            }
            Button("lens.keepEditing", role: .cancel) { pendingCategory = nil }
        } message: { Text("lens.discard.message") }
    }

    private func usesSidebar(width: CGFloat) -> Bool {
#if os(macOS)
        true
#else
        width >= 760 || selectedCategory == .lenses
#endif
    }

    private func selectCategory(_ category: Category?) {
        guard let category, category != selectedCategory else { return }
        if selectedCategory == .lenses && lensesDirty {
            pendingCategory = category; confirmCategoryChange = true
        } else {
            if category == .lenses && !lensesDirty { lensWorkspace = LensWorkspaceDraft(profiles: LensProfileStore.shared.profiles) }
            selectedCategory = category
        }
    }

    private func categoryForm(_ category: Category, includesAbout: Bool = false) -> some View {
        Form {
            Section {
                PhotoPageIntro(title: category.title, description: category.description, symbol: category.symbol)
            }
            switch category {
            case .general:
                workspaceSettings
                if includesAbout { aboutSettings }
            case .cards: cardSettings
            case .saving: saveSettings
            case .lenses: EmptyView()
            case .map: mapSettings
            }
        }
        .photoPageForm()
        .id(category)
#if os(macOS)
        .frame(maxWidth: 620)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .navigationTitle("settings.title")
#else
        .frame(maxWidth: 760)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        .navigationTitle(category.title)
#endif
    }

    private var settingsIntro: some View {
        Section {
            PhotoPageIntro(title: "settings.title", description: "settings.intro", symbol: "gearshape")
        }
    }

    private var workspaceSettings: some View {
        Section {
            Picker("workspace.startup", selection: $workspacePreferences.startup) {
                ForEach(PhotoWorkspace.Tab.featureTabs) { Text($0.title).tag($0) }
            }
            .photoFormMenuPickerStyle()
            Picker("workspace.sharing", selection: $workspacePreferences.sharing) {
                ForEach(PhotoSharingMode.allCases) { Text($0.title).tag($0) }
            }
            .photoFormMenuPickerStyle()
            if workspacePreferences.sharing == .partial {
                ForEach(PhotoWorkspace.Tab.photoTabs) { tab in
                    Toggle(tab.title, isOn: Binding(
                        get: { workspacePreferences.sharedTabs.contains(tab) },
                        set: { enabled in
                            if enabled { workspacePreferences.sharedTabs.insert(tab) }
                            else { workspacePreferences.sharedTabs.remove(tab) }
                        }))
                }
            }
        } footer: { Text("workspace.sharing.description") }
        .animation(reduceMotion ? nil : .smooth(duration: 0.2), value: workspacePreferences.sharing)
    }

    @ViewBuilder private var cardSettings: some View {
        Section {
            Picker(selection: $cardAppearance) {
                Text("settings.appearance.darkroom").tag(CardAppearance.darkroom.rawValue)
                Text("settings.appearance.system").tag(CardAppearance.system.rawValue)
            } label: {
                settingLabel("settings.card.appearance", hint: "settings.appearance.hint")
            }
            .photoFormMenuPickerStyle()
        } header: {
            Text("settings.editor.header")
        } footer: {
            Text("settings.editor.footer")
        }
        Section {
            LabeledContent("card.defaultAuthor") {
                TextField("card.defaultAuthor", text: $card.author)
                    .labelsHidden().multilineTextAlignment(.trailing)
#if os(macOS)
                    .textFieldStyle(.roundedBorder)
                    .frame(maxWidth: 260)
#endif
            }
            Toggle(isOn: $card.resolveLocation) {
                settingLabel("card.resolveLocation", hint: "card.resolveLocation.description")
            }
            Toggle(isOn: $card.preferLensPixelCount) {
                settingLabel("card.preferLensPixelCount", hint: "card.preferLensPixelCount.hint")
            }
        } header: {
            Text("settings.photo.header")
        }
    }

    @ViewBuilder private var saveSettings: some View {
        Section {
            Toggle(isOn: $card.saveOptions.updateOriginal) {
                settingLabel("card.save.update", hint: "settings.save.destination.hint")
            }
        } footer: {
            Text("settings.save.footer")
        }
        CardSaveControls(options: $card.saveOptions)
    }

    @ViewBuilder private var mapSettings: some View {
        Section {
            Picker(selection: $defaultMode) {
                ForEach(MapDisplayMode.allCases) { mode in Text(mode.localizedName).tag(mode.rawValue) }
            } label: {
                settingLabel("settings.default.display.mode", hint: "settings.map.mode.hint")
            }
            .photoFormMenuPickerStyle()
            Picker(selection: $startYear) {
                Text("settings.year.auto").tag(0)
                ForEach(Array((1900...currentYear).reversed()), id: \.self) { Text(String($0)).tag($0) }
            } label: {
                settingLabel("settings.start.year", hint: "settings.start.year.footer")
            }
            .photoFormMenuPickerStyle()
            Picker(selection: $selectedYear) {
                Text("year.filter.all").tag(0)
                ForEach(Array((1900...currentYear).reversed()), id: \.self) { Text(String($0)).tag($0) }
            } label: {
                settingLabel("settings.default.year", hint: "settings.default.year.footer")
            }
            .photoFormMenuPickerStyle()
        } header: {
            Text("settings.map.header")
        }
    }

    private func settingLabel(_ title: LocalizedStringKey, hint: LocalizedStringKey) -> some View {
        Text(title).accessibilityHint(Text(hint))
    }

    @ViewBuilder private var aboutSettings: some View {
        Section("settings.about.header") {
            VStack(alignment: .leading, spacing: 12) {
                Text(verbatim: "\(FuyaoPhotosApp.displayName) \(version)").font(.headline)
                Text("about.features")
                Text(String.localized("about.colors.credit") + "\n\n" + String.localized("settings.apple.notice"))
                    .font(.footnote).foregroundStyle(.secondary)
            }
            .fixedSize(horizontal: false, vertical: true)
            .textSelection(.enabled)
        }
        Section("settings.about.links") {
            Link("AGPL-3.0-only", destination: URL(string: "https://github.com/skyrocketingHong/FuyaoPhotos/blob/main/LICENSE")!)
            Link("GitHub", destination: URL(string: "https://github.com/skyrocketingHong/FuyaoPhotos")!)
        }
    }
}
