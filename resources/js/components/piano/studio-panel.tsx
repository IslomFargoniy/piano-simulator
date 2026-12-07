import {
    Circle,
    Download,
    Minus,
    Play,
    Plus,
    Square,
    Trash2,
    Usb,
} from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Toggle } from '@/components/ui/toggle';
import type { useMetronome } from '@/hooks/use-metronome';
import type { useMidiInput } from '@/hooks/use-midi-input';
import type { useRecorder } from '@/hooks/use-recorder';
import { downloadMidiFile } from '@/lib/piano/midi-file';

type StudioPanelProps = {
    recorder: ReturnType<typeof useRecorder>;
    metronome: ReturnType<typeof useMetronome>;
    midi: ReturnType<typeof useMidiInput>;
};

const MIDI_MESSAGES = {
    idle: null,
    connected: null,
    unsupported: 'Bu brauzer MIDI’ni qo‘llamaydi (Chrome yoki Edge kerak).',
    denied: 'MIDI’ga ruxsat berilmadi.',
} as const;

function formatTime(milliseconds: number): string {
    const totalSeconds = Math.floor(milliseconds / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;

    return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

/** Recording, metronome and MIDI-keyboard controls for free play. */
export default function StudioPanel({
    recorder,
    metronome,
    midi,
}: StudioPanelProps) {
    const hasTake = recorder.take.length > 0;
    const midiMessage =
        midi.status === 'connected'
            ? midi.devices.length > 0
                ? `Ulangan: ${midi.devices.join(', ')}`
                : 'MIDI yoqildi — klaviaturani USB orqali ulang.'
            : MIDI_MESSAGES[midi.status];

    return (
        <div className="flex w-full max-w-3xl flex-col gap-3 rounded-xl border bg-card p-3 text-card-foreground">
            <div className="flex flex-wrap items-center gap-2">
                {recorder.state === 'recording' ? (
                    <Button
                        variant="destructive"
                        size="sm"
                        onClick={recorder.stopRecording}
                    >
                        <Square />
                        To‘xtatish
                    </Button>
                ) : (
                    <Button
                        variant="outline"
                        size="sm"
                        disabled={recorder.state === 'playing'}
                        onClick={recorder.startRecording}
                    >
                        <Circle className="fill-red-500 text-red-500" />
                        Yozish
                    </Button>
                )}
                {recorder.state === 'playing' ? (
                    <Button
                        variant="outline"
                        size="sm"
                        onClick={recorder.stopPlayback}
                    >
                        <Square />
                        To‘xtatish
                    </Button>
                ) : (
                    <Button
                        variant="outline"
                        size="sm"
                        disabled={!hasTake || recorder.state === 'recording'}
                        onClick={recorder.play}
                    >
                        <Play />
                        Tinglash
                    </Button>
                )}
                <span
                    className="min-w-12 text-center text-sm text-muted-foreground tabular-nums"
                    aria-live="off"
                >
                    {formatTime(recorder.elapsed)}
                </span>
                <Button
                    variant="ghost"
                    size="icon"
                    className="size-8"
                    disabled={!hasTake || recorder.state !== 'idle'}
                    onClick={() =>
                        downloadMidiFile(recorder.take, 'pianino-yozuv.mid')
                    }
                    aria-label="Yozuvni MIDI fayl qilib yuklab olish"
                    title="MIDI fayl qilib yuklab olish"
                >
                    <Download />
                </Button>
                <Button
                    variant="ghost"
                    size="icon"
                    className="size-8"
                    disabled={!hasTake || recorder.state !== 'idle'}
                    onClick={recorder.clear}
                    aria-label="Yozuvni o‘chirish"
                    title="Yozuvni o‘chirish"
                >
                    <Trash2 />
                </Button>

                <div className="ml-auto flex items-center gap-1">
                    <Toggle
                        variant="outline"
                        size="sm"
                        pressed={metronome.enabled}
                        onPressedChange={metronome.setEnabled}
                        className="px-2.5"
                    >
                        Metronom
                    </Toggle>
                    <Button
                        variant="ghost"
                        size="icon"
                        className="size-8"
                        onClick={() => metronome.setBpm(metronome.bpm - 5)}
                        aria-label="Sekinroq"
                    >
                        <Minus />
                    </Button>
                    <span className="w-16 text-center text-sm tabular-nums">
                        {metronome.bpm} BPM
                    </span>
                    <Button
                        variant="ghost"
                        size="icon"
                        className="size-8"
                        onClick={() => metronome.setBpm(metronome.bpm + 5)}
                        aria-label="Tezroq"
                    >
                        <Plus />
                    </Button>
                </div>
            </div>

            <div className="hidden items-center gap-2 pointer-fine:flex">
                <Button
                    variant="outline"
                    size="sm"
                    disabled={midi.status === 'connected'}
                    onClick={() => void midi.connect()}
                >
                    <Usb />
                    MIDI klaviatura
                </Button>
                {midiMessage && (
                    <span className="text-xs text-muted-foreground">
                        {midiMessage}
                    </span>
                )}
            </div>
        </div>
    );
}
