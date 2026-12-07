import { Head } from '@inertiajs/react';
import { useState } from 'react';
import Keyboard from '@/components/piano/keyboard';
import PianoControls from '@/components/piano/piano-controls';
import SiteHeader from '@/components/piano/site-header';
import StartOverlay from '@/components/piano/start-overlay';
import {
    computerKeyHints,
    useComputerKeyboard,
} from '@/hooks/use-computer-keyboard';
import { useKeyboardWindow } from '@/hooks/use-keyboard-window';
import { usePiano } from '@/hooks/use-piano';

export default function Piano() {
    const piano = usePiano();
    const keys = useKeyboardWindow();
    const [showNoteNames, setShowNoteNames] = useState(false);

    useComputerKeyboard({
        enabled: piano.status === 'started',
        baseMidi: keys.firstC,
        onNoteOn: piano.noteOn,
        onNoteOff: piano.noteOff,
        onShiftOctave: keys.shiftOctave,
        onSustain: piano.setSustain,
    });

    return (
        <>
            <Head title="Onlayn pianino" />
            <div className="relative flex h-dvh flex-col overflow-hidden bg-background text-foreground">
                <SiteHeader />

                <div className="border-b px-4 py-2">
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
                </div>

                <main className="flex min-h-0 flex-1 flex-col">
                    <div className="flex min-h-0 flex-1 flex-col items-center justify-center gap-2 p-4 text-center text-sm text-muted-foreground">
                        <p className="hidden pointer-fine:block">
                            Klaviaturadan chaling: <Kbd>A</Kbd> <Kbd>S</Kbd>{' '}
                            <Kbd>D</Kbd> <Kbd>F</Kbd> <Kbd>G</Kbd> <Kbd>H</Kbd>{' '}
                            <Kbd>J</Kbd> — oq, <Kbd>W</Kbd> <Kbd>E</Kbd>{' '}
                            <Kbd>T</Kbd> <Kbd>Y</Kbd> <Kbd>U</Kbd> — qora
                            klavishlar. <Kbd>Z</Kbd> / <Kbd>X</Kbd> — oktava,{' '}
                            <Kbd>Probel</Kbd> — pedal.
                        </p>
                        <p className="pointer-fine:hidden">
                            Bir nechta barmoq bilan chaling. Kengroq klaviatura
                            uchun telefonni yonboshlating.
                        </p>
                    </div>

                    <div className="bg-neutral-900 px-1.5 pb-1.5 sm:px-3 sm:pb-3">
                        <div className="h-1.5 bg-red-900" />
                        <div ref={keys.containerRef}>
                            <Keyboard
                                className="h-[42dvh] max-h-72 min-h-36"
                                firstWhite={keys.firstWhite}
                                whiteCount={keys.whiteCount}
                                activeNotes={piano.activeNotes}
                                hints={computerKeyHints(keys.firstC)}
                                showNoteNames={showNoteNames}
                                onNoteOn={piano.noteOn}
                                onNoteOff={piano.noteOff}
                            />
                        </div>
                    </div>
                </main>

                <StartOverlay
                    status={piano.status}
                    progress={piano.progress}
                    onStart={piano.start}
                />
            </div>
        </>
    );
}

function Kbd({ children }: { children: string }) {
    return (
        <kbd className="rounded border bg-muted px-1.5 py-0.5 font-sans text-xs text-foreground">
            {children}
        </kbd>
    );
}
