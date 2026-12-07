import { ChevronLeft, ChevronRight, Volume2 } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Toggle } from '@/components/ui/toggle';
import { noteName } from '@/lib/piano/notes';

type PianoControlsProps = {
    lowestMidi: number;
    highestMidi: number;
    canShiftDown: boolean;
    canShiftUp: boolean;
    onShiftOctave: (direction: 1 | -1) => void;
    sustain: boolean;
    onSustainChange: (enabled: boolean) => void;
    showNoteNames: boolean;
    onShowNoteNamesChange: (enabled: boolean) => void;
    volume: number;
    onVolumeChange: (volume: number) => void;
};

export default function PianoControls({
    lowestMidi,
    highestMidi,
    canShiftDown,
    canShiftUp,
    onShiftOctave,
    sustain,
    onSustainChange,
    showNoteNames,
    onShowNoteNamesChange,
    volume,
    onVolumeChange,
}: PianoControlsProps) {
    return (
        <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
            <div className="flex items-center gap-1">
                <Button
                    variant="outline"
                    size="icon"
                    className="size-8"
                    disabled={!canShiftDown}
                    onClick={() => onShiftOctave(-1)}
                    aria-label="Bir oktava pastga"
                >
                    <ChevronLeft />
                </Button>
                <span className="w-16 text-center text-xs text-muted-foreground tabular-nums">
                    {noteName(lowestMidi)}–{noteName(highestMidi)}
                </span>
                <Button
                    variant="outline"
                    size="icon"
                    className="size-8"
                    disabled={!canShiftUp}
                    onClick={() => onShiftOctave(1)}
                    aria-label="Bir oktava yuqoriga"
                >
                    <ChevronRight />
                </Button>
            </div>

            <div className="flex items-center gap-1">
                <Toggle
                    variant="outline"
                    size="sm"
                    pressed={sustain}
                    onPressedChange={onSustainChange}
                    className="px-2.5"
                >
                    Pedal
                </Toggle>
                <Toggle
                    variant="outline"
                    size="sm"
                    pressed={showNoteNames}
                    onPressedChange={onShowNoteNamesChange}
                    className="px-2.5"
                >
                    Nota nomlari
                </Toggle>
            </div>

            <label className="flex items-center gap-2 text-muted-foreground">
                <Volume2 className="size-4" />
                <span className="sr-only">Ovoz balandligi</span>
                <input
                    type="range"
                    min={0}
                    max={1}
                    step={0.01}
                    value={volume}
                    onChange={(event) =>
                        onVolumeChange(Number(event.target.value))
                    }
                    className="h-1.5 w-24 cursor-pointer accent-primary"
                />
            </label>
        </div>
    );
}
