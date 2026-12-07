import { useEffect, useEffectEvent, useState } from 'react';

const NOTE_OFF = 0x80;
const NOTE_ON = 0x90;
const CONTROL_CHANGE = 0xb0;
const SUSTAIN_CONTROLLER = 64;

export type MidiStatus = 'idle' | 'connected' | 'unsupported' | 'denied';

type Handlers = {
    onNoteOn: (midi: number, velocity: number) => void;
    onNoteOff: (midi: number) => void;
    onSustain: (enabled: boolean) => void;
};

function inputNames(access: MIDIAccess): string[] {
    return [...access.inputs.values()].map((input) => input.name ?? 'MIDI');
}

/** Plays the piano from a hardware MIDI keyboard through the Web MIDI API. */
export function useMidiInput(handlers: Handlers) {
    const [access, setAccess] = useState<MIDIAccess | null>(null);
    const [status, setStatus] = useState<MidiStatus>('idle');
    const [devices, setDevices] = useState<string[]>([]);

    const onMessage = useEffectEvent((event: MIDIMessageEvent) => {
        if (!event.data || event.data.length < 3) {
            return;
        }

        const [statusByte, first, second] = event.data;
        const command = statusByte & 0xf0;

        if (command === NOTE_ON && second > 0) {
            handlers.onNoteOn(first, second / 127);
        } else if (command === NOTE_OFF || command === NOTE_ON) {
            handlers.onNoteOff(first);
        } else if (command === CONTROL_CHANGE && first === SUSTAIN_CONTROLLER) {
            handlers.onSustain(second >= 64);
        }
    });

    useEffect(() => {
        if (!access) {
            return;
        }

        const listener = (event: MIDIMessageEvent) => onMessage(event);
        const attach = () => {
            for (const input of access.inputs.values()) {
                input.onmidimessage = listener;
            }
        };
        const onStateChange = () => {
            attach();
            setDevices(inputNames(access));
        };

        attach();
        access.addEventListener('statechange', onStateChange);

        return () => {
            access.removeEventListener('statechange', onStateChange);

            for (const input of access.inputs.values()) {
                input.onmidimessage = null;
            }
        };
    }, [access]);

    async function connect(): Promise<void> {
        if (!('requestMIDIAccess' in navigator)) {
            setStatus('unsupported');

            return;
        }

        try {
            const granted = await navigator.requestMIDIAccess();
            setAccess(granted);
            setDevices(inputNames(granted));
            setStatus('connected');
        } catch {
            setStatus('denied');
        }
    }

    return { status, devices, connect };
}
