/** Zero to three stars for a score out of 100. */
export function starsFor(score: number): 0 | 1 | 2 | 3 {
    if (score >= 90) {
        return 3;
    }

    if (score >= 70) {
        return 2;
    }

    return score >= 40 ? 1 : 0;
}

export function formatDuration(milliseconds: number): string {
    const totalSeconds = Math.round(milliseconds / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;

    return `${minutes}:${String(seconds).padStart(2, '0')}`;
}
