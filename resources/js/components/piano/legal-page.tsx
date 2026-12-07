import { Head } from '@inertiajs/react';
import type { ReactNode } from 'react';
import SiteHeader from '@/components/piano/site-header';

export type LegalSection = {
    title: string;
    body: ReactNode;
};

type LegalPageProps = {
    title: string;
    intro: ReactNode;
    sections: LegalSection[];
    english: {
        title: string;
        intro: ReactNode;
        sections: LegalSection[];
    };
};

/** A plain reading page with the Uzbek text first and an English copy below. */
export default function LegalPage({
    title,
    intro,
    sections,
    english,
}: LegalPageProps) {
    return (
        <>
            <Head title={title} />
            <div className="flex min-h-dvh flex-col bg-background text-foreground">
                <SiteHeader />
                <main className="mx-auto flex w-full max-w-3xl flex-1 flex-col gap-12 p-4 sm:p-8">
                    <p className="text-sm text-muted-foreground">
                        <a
                            href="#english"
                            className="underline underline-offset-4"
                        >
                            English version below
                        </a>
                    </p>
                    <Document title={title} intro={intro} sections={sections} />
                    <div id="english" className="border-t pt-12" lang="en">
                        <Document {...english} />
                    </div>
                </main>
            </div>
        </>
    );
}

function Document({
    title,
    intro,
    sections,
}: {
    title: string;
    intro: ReactNode;
    sections: LegalSection[];
}) {
    return (
        <article className="flex flex-col gap-8 text-[15px] leading-relaxed">
            <header className="flex flex-col gap-3">
                <h1 className="text-2xl font-semibold">{title}</h1>
                <div className="flex flex-col gap-2 text-muted-foreground">
                    {intro}
                </div>
            </header>
            {sections.map((section) => (
                <section key={section.title} className="flex flex-col gap-2">
                    <h2 className="text-lg font-semibold">{section.title}</h2>
                    <div className="flex flex-col gap-2 [&_li]:ml-5 [&_ul]:list-disc [&_ul]:space-y-1">
                        {section.body}
                    </div>
                </section>
            ))}
        </article>
    );
}

export function Mail({ address }: { address: string | null }) {
    if (!address) {
        return <span>—</span>;
    }

    return (
        <a href={`mailto:${address}`} className="underline underline-offset-4">
            {address}
        </a>
    );
}
