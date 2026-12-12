import AVFoundation
import Foundation
import AdzanNotifDomain

@MainActor
public final class AdhanAudioService: NSObject, ObservableObject {
    @Published public private(set) var isPlaying: Bool = false
    @Published public private(set) var playingLabel: String?
    @Published public private(set) var errorMessage: String?
    @Published public var volume: Float = 0.9 {
        didSet {
            player?.volume = volume
        }
    }

    private var player: AVAudioPlayer?

    public func play(voice: AdhanVoice, customAudioPath: String? = nil, title: String? = nil) {
        errorMessage = nil
        stop()

        let targetURL: URL?
        if let customAudioPath, !customAudioPath.isEmpty {
            let customURL = URL(fileURLWithPath: customAudioPath)
            targetURL = FileManager.default.fileExists(atPath: customURL.path) ? customURL : bundledURL(for: voice)
        } else {
            targetURL = bundledURL(for: voice)
        }

        guard let url = targetURL else {
            errorMessage = "Audio file is unavailable in bundle."
            return
        }

        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playback, mode: .default, options: [.duckOthers])
            try session.setActive(true)

            let audioPlayer = try AVAudioPlayer(contentsOf: url)
            audioPlayer.delegate = self
            audioPlayer.volume = volume
            audioPlayer.prepareToPlay()
            audioPlayer.play()

            self.player = audioPlayer
            self.isPlaying = true
            self.playingLabel = title ?? voice.localizedTitle(language: .english)
        } catch {
            self.errorMessage = "Could not play Adhan audio: \(error.localizedDescription)"
            self.isPlaying = false
        }
    }

    public func stop() {
        player?.stop()
        player = nil
        isPlaying = false
        playingLabel = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    public func importCustomAudio(from securityScopedURL: URL) -> Result<String, Error> {
        let accessed = securityScopedURL.startAccessingSecurityScopedResource()
        defer {
            if accessed { securityScopedURL.stopAccessingSecurityScopedResource() }
        }

        do {
            let supportDir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            let audioDir = supportDir.appendingPathComponent("AdzanNotif/CustomAudio", isDirectory: true)
            try FileManager.default.createDirectory(at: audioDir, withIntermediateDirectories: true)

            let ext = securityScopedURL.pathExtension.isEmpty ? "mp3" : securityScopedURL.pathExtension
            let destURL = audioDir.appendingPathComponent("custom_adhan.\(ext)")
            if FileManager.default.fileExists(atPath: destURL.path) {
                try FileManager.default.removeItem(at: destURL)
            }
            try FileManager.default.copyItem(at: securityScopedURL, to: destURL)
            return .success(destURL.path)
        } catch {
            return .failure(error)
        }
    }

    private func bundledURL(for voice: AdhanVoice) -> URL? {
        if voice == .systemDefault {
            return Bundle.main.url(forResource: "chime_notif", withExtension: "caf")
                ?? Bundle.main.url(forResource: "chime_notif", withExtension: "caf", subdirectory: "Audio")
        }
        return Bundle.main.url(forResource: voice.rawResName, withExtension: "mp3")
            ?? Bundle.main.url(forResource: voice.rawResName, withExtension: "mp3", subdirectory: "Audio")
            ?? Bundle.main.url(forResource: "\(voice.rawResName)_notif", withExtension: "caf")
            ?? Bundle.main.url(forResource: "\(voice.rawResName)_notif", withExtension: "caf", subdirectory: "Audio")
    }
}

extension AdhanAudioService: AVAudioPlayerDelegate {
    public nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        Task { @MainActor in
            self.isPlaying = false
            self.playingLabel = nil
        }
    }
}
