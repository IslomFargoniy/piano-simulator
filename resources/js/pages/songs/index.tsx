import { Head, Link } from '@inertiajs/react';
import { Clock, Music } from 'lucide-react';
import SiteHeader from '@/components/piano/site-header';
import Stars from '@/components/piano/stars';
import { Badge } from '@/components/ui/badge';
import { formatDuration } from '@/lib/piano/score';
import { cn } from '@/lib/utils';
import { show } from '@/routes/songs';
import type { SongSummary } from '@/types';

const DIFFICULTY_CLASS: Record<SongSummary['difficulty'], string> = {
    1: 'border-emerald-500/40 text-emerald-600 dark:text-emerald-400',
    2: 'border-amber-500/40 text-amber-600 dark:text-amber-400',
    3: 'border-red-500/40 text-red-600 dark:text-red-400',
};

export default function SongsIndex({ songs }: { songs: SongSummary[] }) {
    return (
        <>
            <Head title="Qo‘shiqlar" />
            <div className="flex min-h-dvh flex-col bg-background text-foreground">
                <SiteHeader />
                <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col gap-6 p-4 sm:p-6">
                    <div className="flex flex-col gap-1">
                        <h1 className="text-xl font-semibold">Qo‘shiqlar</h1>
                        <p className="text-sm text-muted-foreground">
                            Qo‘shiqni tanlang: notalar klavishlarga tushib
                            keladi, siz esa ularni vaqtida bosasiz.
                        </p>
                    </div>

                    {songs.length === 0 ? (
                        <p className="rounded-xl border border-dashed p-8 text-center text-sm text-muted-foreground">
                            Hozircha qo‘shiqlar yo‘q.
                        </p>
                    ) : (
                        <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                            {songs.map((song) => (
                                <li key={song.id}>
                                    <Link
                                        href={show(song.slug)}
                                        prefetch
                                        className="flex h-full flex-col gap-3 rounded-xl border bg-card p-4 text-card-foreground transition-colors hover:border-foreground/30"
                                    >
                                        <div className="flex items-start justify-between gap-3">
                                            <div className="flex flex-col gap-1">
                                                <h2 className="leading-snug font-medium">
                                                    {song.title}
                                                </h2>
                                                {song.composer && (
                                                    <p className="text-sm text-muted-foreground">
                                                        {song.composer}
                                                    </p>
                                                )}
                                            </div>
                                            <Music className="size-4 shrink-0 text-muted-foreground" />
                                        </div>
                                        <div className="mt-auto flex items-center gap-3 text-xs text-muted-foreground">
                                            <Badge
                                                variant="outline"
                                                className={cn(
                                                    DIFFICULTY_CLASS[
                                                        song.difficulty
                                                    ],
                                                )}
                                            >
                                                {song.difficulty_label}
                                            </Badge>
                                            <span className="inline-flex items-center gap-1">
                                                <Clock className="size-3" />
                                                {formatDuration(
                                                    song.duration_ms,
                                                )}
                                            </span>
                                            {typeof song.best_score ===
                                                'number' && (
                                                <span className="ml-auto inline-flex items-center gap-1.5">
                                                    <Stars
                                                        score={song.best_score}
                                                    />
                                                    {song.best_score}%
                                                </span>
                                            )}
                                        </div>
                                    </Link>
                                </li>
                            ))}
                        </ul>
                    )}
                </main>
            </div>
        </>
    );
}
