import CoreLocation
import MapKit
import SwiftUI
import AdzanNotifDomain

private enum LocationPickerMode: Int, CaseIterable, Identifiable {
    case mapGps = 0
    case offlineCities = 1
    case manual = 2

    var id: Int { rawValue }
}

public struct LocationPickerSheet: View {
    @ObservedObject public var store: AdzanAppStore
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme

    @State private var mode: LocationPickerMode = .mapGps
    @State private var searchQuery: String = ""
    @State private var cityFilter: String = ""
    @State private var draftLocation: LocationInfo
    @State private var manualLatText: String
    @State private var manualLonText: String
    @State private var manualLabelText: String
    @State private var manualTimeZoneId: String
    @State private var manualError: String?

    public init(store: AdzanAppStore) {
        self.store = store
        let initial = store.settings.selectedLocation ?? OfflineCityCatalog.defaultCity()
        _draftLocation = State(initialValue: initial)
        _manualLatText = State(initialValue: String(format: "%.4f", initial.latitude))
        _manualLonText = State(initialValue: String(format: "%.4f", initial.longitude))
        _manualLabelText = State(initialValue: initial.name)
        _manualTimeZoneId = State(initialValue: initial.timeZoneId)
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                Picker("", selection: $mode) {
                    Text(store.strings.mapGpsTab).tag(LocationPickerMode.mapGps)
                    Text(store.strings.offlineCitiesTab).tag(LocationPickerMode.offlineCities)
                    Text(store.strings.manualTab).tag(LocationPickerMode.manual)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)

                switch mode {
                case .mapGps:
                    mapAndGpsView
                case .offlineCities:
                    offlineCitiesView
                case .manual:
                    manualCoordinatesView
                }

                confirmFooter
            }
            .background(AdzanTheme.background(colorScheme).ignoresSafeArea())
            .navigationTitle(store.strings.chooseLocationTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(store.settings.language == .indonesian ? "Batal" : "Cancel") {
                        dismiss()
                    }
                }
            }
        }
    }

    private var mapAndGpsView: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                TextField(
                    store.settings.language == .indonesian
                        ? "Cari kelurahan/kota (mis. Terban, Yogyakarta)"
                        : "Search neighborhood or city (e.g. Terban, Yogyakarta)",
                    text: $searchQuery
                )
                .textFieldStyle(.roundedBorder)
                .submitLabel(.search)
                .onSubmit {
                    Task { await store.locationService.searchPlaces(query: searchQuery) }
                }

                Button {
                    Task {
                        if let resolved = await store.locationService.requestCurrentLocation() {
                            draftLocation = resolved
                            syncManualFields(from: resolved)
                            AdzanHaptics.success()
                        }
                    }
                } label: {
                    if case .locating = store.locationService.gpsState {
                        ProgressView()
                            .frame(width: 44, height: 36)
                    } else {
                        Label("GPS", systemImage: "location.fill")
                            .font(.subheadline.weight(.semibold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                    }
                }
                .background(AdzanTheme.primaryContainer(colorScheme), in: RoundedRectangle(cornerRadius: 10))
                .foregroundStyle(AdzanTheme.primary(colorScheme))
            }
            .padding(.horizontal, 16)

            if case .permissionDenied = store.locationService.gpsState {
                HStack(spacing: 10) {
                    Text(store.strings.locationAccessDeniedBody)
                        .font(.caption)
                        .foregroundStyle(AdzanTheme.text(colorScheme))
                    Spacer()
                    Button(store.strings.openIosSettings) {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    }
                    .font(.caption.weight(.semibold))
                }
                .padding(10)
                .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 10))
                .padding(.horizontal, 16)
            }

            if !store.locationService.searchResults.isEmpty {
                ScrollView {
                    VStack(spacing: 4) {
                        ForEach(store.locationService.searchResults) { item in
                            Button {
                                let picked = LocationInfo(
                                    id: "map_\(Int(item.latitude * 10_000))_\(Int(item.longitude * 10_000))",
                                    name: item.title,
                                    country: item.country,
                                    latitude: item.latitude,
                                    longitude: item.longitude,
                                    elevation: 0.0,
                                    timeZoneId: item.timeZoneId,
                                    isAutoDetected: false,
                                    source: .mapPin
                                )
                                draftLocation = picked
                                syncManualFields(from: picked)
                                searchQuery = item.title
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(item.title)
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundStyle(AdzanTheme.text(colorScheme))
                                        if !item.subtitle.isEmpty {
                                            Text(item.subtitle)
                                                .font(.caption)
                                                .foregroundStyle(AdzanTheme.muted(colorScheme))
                                        }
                                    }
                                    Spacer()
                                    Image(systemName: "mappin.circle.fill")
                                        .foregroundStyle(AdzanTheme.primary(colorScheme))
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 10))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                }
                .frame(maxHeight: 150)
            } else if let err = store.locationService.searchErrorMessage {
                Text(err)
                    .font(.caption)
                    .foregroundStyle(AdzanTheme.muted(colorScheme))
                    .padding(.horizontal, 16)
            }

            DraggableMapRepresentable(
                coordinate: CLLocationCoordinate2D(latitude: draftLocation.latitude, longitude: draftLocation.longitude),
                title: draftLocation.name
            ) { newCoord in
                Task {
                    let resolved = await store.locationService.reverseGeocode(coordinate: newCoord, source: .mapPin)
                    draftLocation = resolved
                    syncManualFields(from: resolved)
                }
            }
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
            .padding(.horizontal, 16)
        }
    }

    private var offlineCitiesView: some View {
        VStack(spacing: 8) {
            TextField(
                store.settings.language == .indonesian ? "Filter 98 kota offline…" : "Filter 98 offline cities…",
                text: $cityFilter
            )
            .textFieldStyle(.roundedBorder)
            .padding(.horizontal, 16)

            List(OfflineCityCatalog.search(query: cityFilter)) { city in
                Button {
                    draftLocation = city
                    syncManualFields(from: city)
                    AdzanHaptics.tap()
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(city.name)
                                .font(.body.weight(.semibold))
                                .foregroundStyle(AdzanTheme.text(colorScheme))
                            Text("\(city.country) • \(city.timeZoneId)")
                                .font(.caption)
                                .foregroundStyle(AdzanTheme.muted(colorScheme))
                        }
                        Spacer()
                        if draftLocation.id == city.id {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundStyle(AdzanTheme.primary(colorScheme))
                        }
                    }
                }
            }
            .listStyle(.insetGrouped)
        }
    }

    private var manualCoordinatesView: some View {
        Form {
            Section(store.settings.language == .indonesian ? "Koordinat Manual" : "Coordinates") {
                TextField("Label", text: $manualLabelText)
                TextField("Latitude (-90..90)", text: $manualLatText)
                    .keyboardType(.numbersAndPunctuation)
                TextField("Longitude (-180..180)", text: $manualLonText)
                    .keyboardType(.numbersAndPunctuation)
                TextField("IANA Timezone (e.g. Asia/Jakarta)", text: $manualTimeZoneId)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }

            if let manualError {
                Section {
                    Text(manualError)
                        .font(.caption)
                        .foregroundStyle(.red)
                }
            }

            Section {
                Button(store.settings.language == .indonesian ? "Terapkan Koordinat" : "Apply Coordinates") {
                    applyManualInputs()
                }
            }
        }
    }

    private var confirmFooter: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(draftLocation.shortLabel)
                .font(.headline)
                .foregroundStyle(AdzanTheme.text(colorScheme))
                .lineLimit(1)
            Text(String(format: "%.4f, %.4f  •  %@", draftLocation.latitude, draftLocation.longitude, draftLocation.timeZoneId))
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.muted(colorScheme))

            Button {
                if mode == .manual {
                    applyManualInputs()
                    if manualError != nil { return }
                }
                store.updateLocation(draftLocation)
                AdzanHaptics.success()
                dismiss()
            } label: {
                Text(store.strings.useThisLocation)
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 12)
            }
            .buttonStyle(.borderedProminent)
            .tint(AdzanTheme.primary(colorScheme))
        }
        .padding(16)
        .background(AdzanTheme.surface(colorScheme))
        .overlay(Divider(), alignment: .top)
    }

    private func syncManualFields(from loc: LocationInfo) {
        manualLabelText = loc.name
        manualLatText = String(format: "%.4f", loc.latitude)
        manualLonText = String(format: "%.4f", loc.longitude)
        manualTimeZoneId = loc.timeZoneId
    }

    private func applyManualInputs() {
        manualError = nil
        guard let lat = Double(manualLatText.replacingOccurrences(of: ",", with: ".")),
              (-90.0...90.0).contains(lat),
              let lon = Double(manualLonText.replacingOccurrences(of: ",", with: ".")),
              (-180.0...180.0).contains(lon) else {
            manualError = "Enter valid latitude (-90..90) and longitude (-180..180)."
            return
        }
        let tz = manualTimeZoneId.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedTz = TimeZone(identifier: tz) != nil
            ? tz
            : OfflineTimezoneResolver.resolve(latitude: lat, longitude: lon)
        let label = manualLabelText.trimmingCharacters(in: .whitespacesAndNewlines)
        draftLocation = LocationInfo(
            id: "manual_\(Int(lat * 10_000))_\(Int(lon * 10_000))",
            name: label.isEmpty ? String(format: "%.4f, %.4f", lat, lon) : label,
            country: "",
            latitude: lat,
            longitude: lon,
            elevation: 0.0,
            timeZoneId: resolvedTz,
            isAutoDetected: false,
            source: .manual
        )
        manualTimeZoneId = resolvedTz
    }
}

private struct DraggableMapRepresentable: UIViewRepresentable {
    let coordinate: CLLocationCoordinate2D
    let title: String
    let onCoordinateSelected: (CLLocationCoordinate2D) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(onCoordinateSelected: onCoordinateSelected)
    }

    func makeUIView(context: Context) -> MKMapView {
        let map = MKMapView(frame: .zero)
        map.delegate = context.coordinator
        map.showsCompass = true
        map.showsScale = true

        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handleTap(_:)))
        map.addGestureRecognizer(tap)

        let annotation = MKPointAnnotation()
        annotation.coordinate = coordinate
        annotation.title = title
        map.addAnnotation(annotation)

        let region = MKCoordinateRegion(
            center: coordinate,
            span: MKCoordinateSpan(latitudeDelta: 0.08, longitudeDelta: 0.08)
        )
        map.setRegion(region, animated: false)
        return map
    }

    func updateUIView(_ uiView: MKMapView, context: Context) {
        let existing = uiView.annotations.compactMap { $0 as? MKPointAnnotation }.first
        if let existing {
            let dist = abs(existing.coordinate.latitude - coordinate.latitude) + abs(existing.coordinate.longitude - coordinate.longitude)
            existing.title = title
            if dist > 0.0005 {
                existing.coordinate = coordinate
                let region = MKCoordinateRegion(
                    center: coordinate,
                    span: uiView.region.span.latitudeDelta > 5 ? MKCoordinateSpan(latitudeDelta: 0.08, longitudeDelta: 0.08) : uiView.region.span
                )
                uiView.setRegion(region, animated: true)
            }
        }
    }

    final class Coordinator: NSObject, MKMapViewDelegate {
        let onCoordinateSelected: (CLLocationCoordinate2D) -> Void

        init(onCoordinateSelected: @escaping (CLLocationCoordinate2D) -> Void) {
            self.onCoordinateSelected = onCoordinateSelected
        }

        @objc func handleTap(_ gesture: UITapGestureRecognizer) {
            guard let mapView = gesture.view as? MKMapView else { return }
            let pt = gesture.location(in: mapView)
            let coord = mapView.convert(pt, toCoordinateFrom: mapView)
            if let ann = mapView.annotations.compactMap({ $0 as? MKPointAnnotation }).first {
                ann.coordinate = coord
            }
            onCoordinateSelected(coord)
        }

        func mapView(_ mapView: MKMapView, viewFor annotation: MKAnnotation) -> MKAnnotationView? {
            guard !(annotation is MKUserLocation) else { return nil }
            let id = "AdzanPin"
            let view = (mapView.dequeueReusableAnnotationView(withIdentifier: id) as? MKMarkerAnnotationView)
                ?? MKMarkerAnnotationView(annotation: annotation, reuseIdentifier: id)
            view.annotation = annotation
            view.isDraggable = true
            view.markerTintColor = UIColor(red: 0, green: 108 / 255.0, blue: 76 / 255.0, alpha: 1)
            return view
        }

        func mapView(
            _ mapView: MKMapView,
            annotationView view: MKAnnotationView,
            didChange newState: MKAnnotationView.DragState,
            fromOldState oldState: MKAnnotationView.DragState
        ) {
            if newState == .ending, let coord = view.annotation?.coordinate {
                onCoordinateSelected(coord)
            }
        }
    }
}
