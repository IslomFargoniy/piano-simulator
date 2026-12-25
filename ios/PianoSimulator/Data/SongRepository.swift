import Foundation

/**
 * Songs come from the server and are copied to disk, so everything that was
 * opened once keeps working offline. Scores are only saved for signed-in players.
 */
nonisolated struct SongRepository: Sendable {
    let api: PianoAPI

    private static var folder: URL { URL.applicationSupportDirectory.appending(path: "songs") }

    func songs() async throws -> [Song] {
        try await cached("songs.json") { try await api.songs() }
    }

    func song(_ slug: String) async throws -> Song {
        try await cached("song-\(slug).json") { try await api.song(slug) }
    }

    /** Returns the player's best score for the song after this run. */
    func saveScore(slug: String, score: Int) async throws -> Int {
        try await api.saveScore(slug: slug, score: score).bestScore
    }

    /** Network first; the last saved copy only when the network fails. */
    private func cached<T: Codable>(_ name: String, fetch: () async throws -> T) async throws -> T {
        let file = Self.folder.appending(path: name)

        do {
            let value = try await fetch()
            try? FileManager.default.createDirectory(at: Self.folder, withIntermediateDirectories: true)
            try? JSONEncoder().encode(value).write(to: file, options: .atomic)
            return value
        } catch {
            guard let data = try? Data(contentsOf: file), let value = try? JSONDecoder().decode(T.self, from: data) else {
                throw error
            }

            return value
        }
    }
}
