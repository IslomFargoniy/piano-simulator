import { Head, Link, router, usePage } from '@inertiajs/react';
import { ArrowLeft, Play, RotateCcw, Square } from 'lucide-react';
import { useState } from 'react';
import Keyboard from '@/components/piano/keyboard';
import NoteFall from '@/components/piano/note-fall';
import PianoControls from '@/components/piano/piano-controls';
import SiteHeader from '@/components/piano/site-header';
import Stars from '@/components/piano/stars';
import { Button } from '@/components/ui/button';
import { Spinner } from '@/components/ui/spinner';
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group';
import {
    computerKeyHints,
    useComputerKeyboard,
} from '@/hooks/use-computer-keyboard';
import { useKeyboardWindow } from '@/hooks/use-keyboard-window';
import { useMidiInput } from '@/hooks/use-midi-input';
import { usePiano } from '@/hooks/use-piano';
import { useSongSession } from '@/hooks/use-song-session';
import type {
    PracticeHand,
    PracticeMode,
    SessionResult,
} from '@/hooks/use-song-session';
import { login } from '@/routes';
import { index as songsIndex } from '@/routes/songs';
import { store as storeProgress } from '@/routes/songs/progress';
import type { Song } from '@/types';

const MODES: { value: PracticeMode; label: string; hint: string }[] = [
    {
        value: 'wait',
        label: 'Kutish',
        hint: 'Qo‘shiq har bir notada to‘xtab, to‘g‘ri klavishni bosishingizni kutadi.',
    },
    {
        value: 'rhythm',
        label: 'Ritm',
        hint: 'Qo‘shiq to‘xtamaydi: notalarni klavishga yetgan paytda bosing.',
    },
    {
        value: 'listen',
        label: 'Tinglash',
        hint: 'Qo‘shiqni pianino o‘zi chalib beradi.',
    },
];

const SPEEDS = [0.5, 0.75, 1];

const HANDS: { value: PracticeHand; label: string }[] = [
    { value: 'both', label: 'Ikkala qo‘l' },
    { value: 'right', label: 'O‘ng' },
    { value: 'left', label: 'Chap' },
];

type SongShowProps = {
    song: Song;
    bestScore: number | null;
};

export default function SongShow({ song, bestScore }: SongShowProps) {
    const { auth } = usePage().props;
    const piano = usePiano();
    const [mode, setMode] = useState<PracticeMode>('wait');
    const [hand, setHand] = useState<PracticeHand>('both');
    const [speed, setSpeed] = useState(1);
    const [showNoteNames, setShowNoteNames] = useState(false);

    const pitches = song.notes.map((note) => note.midi);
    const keys = useKeyboardWindow({
        fit: { low: Math.min(...pitches), high: Math.max(...pitches) },
    });
    const hasBothHands =
        song.notes.some((note) => note.hand === 'left') &&
        song.notes.some((note) => note.hand === 'right');

    function saveResult(result: SessionResult | null): void {
        if (!result || !auth.user) {
            return;
        }

        router.post(
            storeProgress.url(song.slug),
            { score: result.score },
            {
                preserveScroll: true,
                preserveState: true,
                only: ['bestScore'],
            },
        );
    }

    const session = useSongSession({
        notes: song.notes,
        mode,
        hand,
        speed,
        piano,
        onFinish: saveResult,
    });

    function playNoteOn(midi: number, velocity: number): void {
        piano.noteOn(midi, velocity);
        session.notePlayed(midi);
    }

    const midi = useMidiInput({
        onNoteOn: playNoteOn,
        onNoteOff: piano.noteOff,
        onSustain: piano.setSustain,
    });

    useComputerKeyboard({
        enabled: piano.status === 'started',
        baseMidi: keys.firstC,
        onNoteOn: playNoteOn,
        onNoteOff: piano.noteOff,
        onShiftOctave: keys.shiftOctave,
        onSustain: piano.setSustain,
    });

    function begin(): void {
        piano.start();
        session.start();
    }

    // Changing a setting mid-song would make the score meaningless: start over.
    function changeSetting(apply: () => void): void {
        session.stop();
        piano.allNotesOff();
        apply();
    }

    const activeMode = MODES.find((option) => option.value === mode);
    const running = session.status === 'running';

    return (
        <>
            <Head title={song.title} />
            <div className="flex h-dvh flex-col overflow-hidden bg-background text-foreground">
                <SiteHeader />

                <div className="flex flex-col gap-2 border-b px-4 py-2">
                    <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
                        <Button
                            variant="ghost"
                            size="icon"
                            className="size-8"
                            asChild
                        >
                            <Link
                                href={songsIndex()}
                                aria-label="Qo‘shiqlar ro‘yxatiga qaytish"
                            >
                                <ArrowLeft />
                            </Link>
                        </Button>
                        <div className="mr-auto flex min-w-0 flex-col">
                            <h1 className="truncate text-sm font-medium">
                                {song.title}
                            </h1>
                            <p className="truncate text-xs text-muted-foreground">
                                {[
                                    song.composer,
                                    bestScore === null
                                        ? null
                                        : `Eng yaxshi natija: ${bestScore}%`,
                                ]
                                    .filter(Boolean)
                                    .join(' · ')}
                            </p>
                        </div>

                        <ToggleGroup
                            type="single"
                            variant="outline"
                            size="sm"
                            value={mode}
                            onValueChange={(value) => {
                                if (value) {
                                    changeSetting(() =>
                                        setMode(value as PracticeMode),
                                    );
                                }
                            }}
                            aria-label="Mashq rejimi"
                        >
                            {MODES.map((option) => (
                                <ToggleGroupItem
                                    key={option.value}
                                    value={option.value}
                                    className="px-2.5"
                                >
                                    {option.label}
                                </ToggleGroupItem>
                            ))}
                        </ToggleGroup>

                        <ToggleGroup
                            type="single"
                            variant="outline"
                            size="sm"
                            value={String(speed)}
                            onValueChange={(value) => {
                                if (value) {
                                    changeSetting(() =>
                                        setSpeed(Number(value)),
                                    );
                                }
                            }}
                            aria-label="Tezlik"
                        >
                            {SPEEDS.map((option) => (
                                <ToggleGroupItem
                                    key={option}
                                    value={String(option)}
                                    className="px-2.5 tabular-nums"
                                >
                                    {option}×
                                </ToggleGroupItem>
                            ))}
                        </ToggleGroup>

                        {hasBothHands && mode !== 'listen' && (
                            <ToggleGroup
                                type="single"
                                variant="outline"
                                size="sm"
                                value={hand}
                                onValueChange={(value) => {
                                    if (value) {
                                        changeSetting(() =>
                                            setHand(value as PracticeHand),
                                        );
                                    }
                                }}
                                aria-label="Qaysi qo‘l bilan chalasiz"
                            >
                                {HANDS.map((option) => (
                                    <ToggleGroupItem
                                        key={option.value}
                                        value={option.value}
                                        className="px-2.5"
                                    >
                                        {option.label}
                                    </ToggleGroupItem>
                                ))}
                            </ToggleGroup>
                        )}

                        {running ? (
                            <Button
                                variant="outline"
                                size="sm"
                                onClick={() => changeSetting(() => {})}
                            >
                                <Square />
                                To‘xtatish
                            </Button>
                        ) : (
                            <Button
                                size="sm"
                                disabled={piano.status === 'loading'}
                                onClick={begin}
                            >
                                <Play />
                                Boshlash
                            </Button>
                        )}
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
                        <PianoControls
                            lowestMidi={keys.lowestMidi}
                            highestMidi={keys.highestMidi}
                            canShiftDown={keys.canShiftDown}
                            canShiftUp={keys.canShiftUp}
                            onShiftOctave={keys.shiftOctave}
                            sustain={piano.sustain}
                            onSustainChange={piano.setSustain}
                            showNoteNames={showNoteNames}
                            onShowNoteNamesChange={setShowNoteNames}
                            volume={piano.volume}
                            onVolumeChange={piano.setVolume}
                        />
                        {midi.status !== 'connected' && (
                            <Button
                                variant="ghost"
                                size="sm"
                                className="hidden pointer-fine:inline-flex"
                                onClick={() => void midi.connect()}
                            >
                                MIDI klaviatura
                            </Button>
                        )}
                    </div>
                </div>

                <main className="flex min-h-0 flex-1 flex-col bg-neutral-950">
                    <div className="relative min-h-0 flex-1 px-1.5 sm:px-3">
                        <NoteFall
                            notes={song.notes}
                            duration={song.duration_ms}
                            firstWhite={keys.firstWhite}
                            whiteCount={keys.whiteCount}
                            getFrame={session.getFrame}
                        />

                        {!running && (
                            <div className="absolute inset-0 flex items-center justify-center bg-neutral-950/70 p-4">
                                <div className="flex w-full max-w-sm flex-col items-center gap-3 rounded-xl border bg-card p-5 text-center text-card-foreground">
                                    {session.status === 'finished' &&
                                    session.result ? (
                                        <>
                                            <Stars
                                                score={session.result.score}
                                                className="[&_svg]:size-7"
                                            />
                                            <p className="text-3xl font-semibold tabular-nums">
                                                {session.result.score}%
                                            </p>
                                            <p className="text-sm text-muted-foreground">
                                                To‘g‘ri: {session.result.hits} /{' '}
                                                {session.result.total} · Xato
                                                bosishlar:{' '}
                                                {session.result.wrong}
                                                {mode === 'rhythm' &&
                                                    ` · O‘tkazib yuborilgan: ${session.result.missed}`}
                                            </p>
                                            {!auth.user && (
                                                <p className="text-sm text-muted-foreground">
                                                    Natijalarni saqlash uchun{' '}
                                                    <Link
                                                        href={login()}
                                                        className="text-foreground underline underline-offset-4"
                                                    >
                                                        tizimga kiring
                                                    </Link>
                                                    .
                                                </p>
                                            )}
                                        </>
                                    ) : (
                                        <p className="text-sm text-muted-foreground">
                                            {activeMode?.hint}
                                        </p>
                                    )}

                                    {piano.status === 'failed' ? (
                                        <p className="text-sm text-destructive">
                                            Tovushlarni yuklab bo‘lmadi.
                                            Sahifani yangilang.
                                        </p>
                                    ) : (
                                        <Button
                                            size="lg"
                                            disabled={
                                                piano.status === 'loading'
                                            }
                                            onClick={begin}
                                        >
                                            {piano.status === 'loading' ? (
                                                <Spinner />
                                            ) : session.status ===
                                              'finished' ? (
                                                <RotateCcw />
                                            ) : (
                                                <Play />
                                            )}
                                            {piano.status === 'loading'
                                                ? `Yuklanmoqda… ${Math.round(piano.progress * 100)}%`
                                                : session.status === 'finished'
                                                  ? 'Qayta chalish'
                                                  : 'Boshlash'}
                                        </Button>
                                    )}

                                    {!keys.fits && (
                                        <p className="text-xs text-muted-foreground">
                                            Bu qo‘shiq ekranga sig‘madi —
                                            telefonni yonboshlating.
                                        </p>
                                    )}
                                </div>
                            </div>
                        )}
                    </div>

                    <div className="bg-neutral-900 px-1.5 pb-1.5 sm:px-3 sm:pb-3">
                        <div className="h-1.5 bg-red-900" />
                        <div ref={keys.containerRef}>
                            <Keyboard
                                className="h-[32dvh] max-h-60 min-h-28"
                                firstWhite={keys.firstWhite}
                                whiteCount={keys.whiteCount}
                                activeNotes={piano.activeNotes}
                                targetNotes={session.targets}
                                hints={computerKeyHints(keys.firstC)}
                                showNoteNames={showNoteNames}
                                onNoteOn={playNoteOn}
                                onNoteOff={piano.noteOff}
                            />
                        </div>
                    </div>
                </main>
            </div>
        </>
    );
}
