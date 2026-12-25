import Foundation

/** Times are milliseconds at the song's own tempo. */
nonisolated struct SongNote: Codable, Equatable, Sendable {
    let midi: Int
    let start: Int
    let duration: Int
    let hand: String

    var isLeftHand: Bool { hand == "left" }
}

nonisolated struct Song: Codable, Identifiable, Equatable, Sendable {
    let id: Int
    let slug: String
    let title: String
    let composer: String?
    /** 1 easy, 2 medium, 3 hard. */
    let difficulty: Int
    let difficultyLabel: String
    let bpm: Int
    let durationMs: Int
    /** MIDI pitches of the melody's opening, for the picture on the song card. */
    let preview: [Int]?
    /** Present only for a signed-in player; nil until the song is played. */
    var bestScore: Int?
    /** Present only when one song is fetched. */
    let notes: [SongNote]?

    enum CodingKeys: String, CodingKey {
        case id, slug, title, composer, difficulty, bpm, preview, notes
        case difficultyLabel = "difficulty_label"
        case durationMs = "duration_ms"
        case bestScore = "best_score"
    }
}

nonisolated struct DataEnvelope<T: Codable & Sendable>: Codable, Sendable {
    let data: T
}

nonisolated struct User: Codable, Sendable {
    let id: Int
    let name: String
    let email: String
}

nonisolated struct AuthResponse: Codable, Sendable {
    let token: String
    let user: User
}

nonisolated struct ProgressRecord: Codable, Sendable {
    let songId: Int
    let bestScore: Int
    let plays: Int

    enum CodingKeys: String, CodingKey {
        case plays
        case songId = "song_id"
        case bestScore = "best_score"
    }
}
