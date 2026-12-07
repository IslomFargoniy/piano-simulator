export type Hand = 'left' | 'right';

/** Times are milliseconds at the song's own tempo. */
export type SongNote = {
    midi: number;
    start: number;
    duration: number;
    hand: Hand;
};

export type SongSummary = {
    id: number;
    slug: string;
    title: string;
    composer: string | null;
    difficulty: 1 | 2 | 3;
    difficulty_label: string;
    bpm: number;
    duration_ms: number;
    /** MIDI pitches of the melody's opening, for a small picture of the tune. */
    preview: number[];
    /** Present only for signed-in players; null until the song is played. */
    best_score?: number | null;
};

export type Song = SongSummary & { notes: SongNote[] };
