import SwiftUI

private let minBPM = 40
private let maxBPM = 240
private let bpmStep = 5

/** Screen 1 of the design: a toolbar and a keyboard that fills the rest. */
struct FreePlayScreen: View {
    let open: (Route) -> Void

    @Environment(AppContainer.self) private var container
    @State private var recorder: Recorder?
    @State private var showNoteNames = false
    /** The first white key chosen with the octave arrows; nil keeps the default window. */
    @State private var chosenFirst: Int?
    @State private var metronomeOn = false
    @State private var bpm = 100
    @State private var metronomeOpen = false

    private var piano: Piano { container.piano }

    var body: some View {
        GeometryReader { geometry in
            let compact = geometry.size.width < 780
            let base = KeyWindow.forWidth(geometry.size.width)
            let window = withFirst(base, chosenFirst)

            VStack(spacing: 0) {
                HStack(spacing: 10) {
                    HStack(spacing: 6) {
                        IconBarButton(systemImage: "chevron.left", label: Strings.octaveDown, enabled: window.canShiftDown) {
                            chosenFirst = window.shifted(by: -1).firstWhite
                        }
                        Text("\(Notes.name(window.lowestMidi))–\(Notes.name(window.highestMidi))")
                            .font(.system(size: 13))
                            .foregroundStyle(PianoColors.muted)
                            .frame(width: 56)
                            .lineLimit(1)
                            .minimumScaleFactor(0.8)
                        IconBarButton(systemImage: "chevron.right", label: Strings.octaveUp, enabled: window.canShiftUp) {
                            chosenFirst = window.shifted(by: 1).firstWhite
                        }
                    }

                    BarButton(selected: piano.sustain, action: { setPedal(!piano.sustain) }) { Text(Strings.pedal) }
                    BarButton(selected: showNoteNames, action: { showNoteNames.toggle() }) {
                        Text(compact ? Strings.noteNamesShort : Strings.noteNames)
                    }

                    Spacer(minLength: 0)

                    if let recorder {
                        RecordButton(recorder: recorder)
                    }

                    BarButton(selected: metronomeOn, action: { metronomeOpen = true }) {
                        Text(Strings.bpm(bpm)).monospacedDigit()
                    }
                    .popover(isPresented: $metronomeOpen) {
                        MetronomePanel(enabled: metronomeOn, bpm: bpm, onChange: updateMetronome)
                            .presentationCompactAdaptation(.popover)
                    }

                    BarButton(primary: true, action: { open(.songs) }) {
                        Image(systemName: "music.note").font(.system(size: 16, weight: .semibold))
                        if !compact { Text(Strings.songs) }
                    }
                    .accessibilityLabel(Strings.songs)

                    IconBarButton(systemImage: "person.fill", label: Strings.profile, round: true) { open(.profile) }
                }
                .padding(.horizontal, 14)
                .frame(height: 56)

                PianoColors.felt.frame(height: 6)

                PianoKeyboard(
                    window: window,
                    activeNotes: piano.activeNotes,
                    showNoteNames: showNoteNames,
                    onNoteOn: { midi, velocity in
                        piano.noteOn(midi, velocity: velocity)
                        recorder?.noteOn(midi, velocity: velocity)
                    },
                    onNoteOff: { midi in
                        piano.noteOff(midi)
                        recorder?.noteOff(midi)
                    }
                )
                .padding([.horizontal, .bottom], 6)
                .background(PianoColors.stage)
            }
        }
        .onAppear {
            if recorder == nil { recorder = Recorder(piano: piano) }
            piano.setMetronome(metronomeOn, bpm: bpm)
        }
        .onDisappear {
            // Leaving the screen: stop the metronome, a running take and the pedal.
            recorder?.stopRecording()
            recorder?.stopPlayback()
            piano.setMetronome(false, bpm: bpm)
            piano.updateSustain(false)
            piano.allNotesOff()
        }
    }

    private func withFirst(_ base: KeyWindow, _ first: Int?) -> KeyWindow {
        var window = base
        window.firstWhite = (first ?? base.firstWhite).clamped(0, Notes.whiteKeys.count - base.whiteCount)
        return window
    }

    private func updateMetronome(_ enabled: Bool, _ tempo: Int) {
        metronomeOn = enabled
        bpm = tempo.clamped(minBPM, maxBPM)
        piano.setMetronome(metronomeOn, bpm: bpm)
    }

    private func setPedal(_ down: Bool) {
        piano.updateSustain(down)
        recorder?.pedal(down)
    }
}

/** One button for the whole take: record, stop, then a menu to hear, redo or delete it. */
private struct RecordButton: View {
    let recorder: Recorder

    var body: some View {
        switch recorder.state {
        case .recording:
            BarButton(selected: true, action: recorder.stopRecording) { stopLabel }
        case .playing:
            BarButton(selected: true, action: recorder.stopPlayback) { stopLabel }
        case .idle:
            if recorder.hasTake {
                Menu {
                    Button(Strings.listenTake, systemImage: "play.fill") { recorder.play() }
                    Button(Strings.recordAgain, systemImage: "record.circle") { recorder.startRecording() }
                    Button(Strings.deleteTake, systemImage: "trash", role: .destructive) { recorder.clear() }
                } label: {
                    recordLabel(Strings.recording)
                        .padding(.horizontal, 14)
                        .frame(height: controlHeight)
                        .background(PianoColors.panel, in: RoundedRectangle(cornerRadius: 10))
                        .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(PianoColors.line, lineWidth: 1))
                }
            } else {
                BarButton(action: recorder.startRecording) { recordLabel(Strings.record) }
            }
        }
    }

    private var stopLabel: some View {
        HStack(spacing: 8) {
            Image(systemName: "stop.fill").font(.system(size: 14)).accessibilityLabel(Strings.stop)
            Text(formatTime(recorder.elapsedMs)).monospacedDigit()
        }
    }

    private func recordLabel(_ title: String) -> some View {
        HStack(spacing: 8) {
            Circle().fill(PianoColors.red).frame(width: 12, height: 12)
            Text(title)
        }
        .font(.system(size: 14, weight: .medium))
        .foregroundStyle(PianoColors.text)
    }

    private func formatTime(_ milliseconds: Int) -> String {
        let seconds = milliseconds / 1000
        return String(format: "%02d:%02d", seconds / 60, seconds % 60)
    }
}

private struct MetronomePanel: View {
    let enabled: Bool
    let bpm: Int
    let onChange: (Bool, Int) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Toggle(isOn: Binding(get: { enabled }, set: { onChange($0, bpm) })) {
                Text(Strings.metronome).font(.system(size: 14))
            }
            .tint(PianoColors.skyDeep)

            HStack(spacing: 10) {
                IconBarButton(systemImage: "minus", label: Strings.slower) { onChange(enabled, bpm - bpmStep) }
                Text(Strings.bpm(bpm)).font(.system(size: 14)).monospacedDigit().frame(width: 76)
                IconBarButton(systemImage: "plus", label: Strings.faster) { onChange(enabled, bpm + bpmStep) }
            }
        }
        .foregroundStyle(PianoColors.text)
        .padding(16)
        .frame(width: 240)
        .background(PianoColors.panel)
    }
}
