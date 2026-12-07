import { Head, Link } from '@inertiajs/react';
import Stars from '@/components/piano/stars';
import { Button } from '@/components/ui/button';
import { dashboard } from '@/routes';
import { index as songsIndex, show as songShow } from '@/routes/songs';

type Result = {
    slug: string;
    title: string;
    composer: string | null;
    difficulty_label: string;
    best_score: number;
    plays: number;
};

type DashboardProps = {
    results: Result[];
    songCount: number;
};

export default function Dashboard({ results, songCount }: DashboardProps) {
    const totalPlays = results.reduce((sum, result) => sum + result.plays, 0);
    const average =
        results.length === 0
            ? null
            : Math.round(
                  results.reduce((sum, result) => sum + result.best_score, 0) /
                      results.length,
              );

    const stats = [
        {
            label: 'Chalingan qo‘shiqlar',
            value: `${results.length} / ${songCount}`,
        },
        {
            label: 'O‘rtacha natija',
            value: average === null ? '—' : `${average}%`,
        },
        { label: 'Jami mashqlar', value: String(totalPlays) },
    ];

    return (
        <>
            <Head title="Natijalarim" />
            <div className="flex h-full flex-1 flex-col gap-4 overflow-x-auto rounded-xl p-4">
                <dl className="grid gap-4 md:grid-cols-3">
                    {stats.map((stat) => (
                        <div
                            key={stat.label}
                            className="flex flex-col gap-1 rounded-xl border border-sidebar-border/70 p-4 dark:border-sidebar-border"
                        >
                            <dt className="text-sm text-muted-foreground">
                                {stat.label}
                            </dt>
                            <dd className="text-2xl font-semibold tabular-nums">
                                {stat.value}
                            </dd>
                        </div>
                    ))}
                </dl>

                {results.length === 0 ? (
                    <div className="flex flex-1 flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-sidebar-border/70 p-8 text-center dark:border-sidebar-border">
                        <p className="text-sm text-muted-foreground">
                            Hali birorta qo‘shiq chalmadingiz. Birinchisini
                            tanlang — natijangiz shu yerda saqlanadi.
                        </p>
                        <Button asChild>
                            <Link href={songsIndex()}>
                                Qo‘shiqlarni ko‘rish
                            </Link>
                        </Button>
                    </div>
                ) : (
                    <ul className="flex flex-col divide-y rounded-xl border border-sidebar-border/70 dark:border-sidebar-border">
                        {results.map((result) => (
                            <li key={result.slug}>
                                <Link
                                    href={songShow(result.slug)}
                                    className="flex items-center justify-between gap-4 p-4 hover:bg-accent/50"
                                >
                                    <div className="flex min-w-0 flex-col gap-0.5">
                                        <span className="truncate font-medium">
                                            {result.title}
                                        </span>
                                        <span className="truncate text-sm text-muted-foreground">
                                            {[
                                                result.composer,
                                                result.difficulty_label,
                                                `${result.plays} marta chalingan`,
                                            ]
                                                .filter(Boolean)
                                                .join(' · ')}
                                        </span>
                                    </div>
                                    <div className="flex shrink-0 items-center gap-2 tabular-nums">
                                        <Stars score={result.best_score} />
                                        {result.best_score}%
                                    </div>
                                </Link>
                            </li>
                        ))}
                    </ul>
                )}
            </div>
        </>
    );
}

Dashboard.layout = {
    breadcrumbs: [
        {
            title: 'Natijalarim',
            href: dashboard(),
        },
    ],
};
