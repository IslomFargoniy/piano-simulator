// C interface of the sample-based piano mixer (PianoEngine.cpp), used from Swift
// through the bridging header. Every call is safe from any thread except
// piano_engine_load_sample, which must not overlap rendering of that sample.

#ifndef PIANO_ENGINE_H
#define PIANO_ENGINE_H

#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/** Number of recorded notes: every third key from A0 to C8. */
int piano_engine_sample_count(void);

void piano_engine_load_sample(int index, const int16_t *data, int length, int sample_rate);

void piano_engine_note_on(int midi, float velocity);
void piano_engine_note_off(int midi);
void piano_engine_set_sustain(bool enabled);
void piano_engine_all_notes_off(void);
void piano_engine_set_volume(float volume);
void piano_engine_set_metronome(bool enabled, float bpm);

/** Called from the real-time audio thread: writes mono output into `output`. */
void piano_engine_render(float *output, int frames, float sample_rate);

#ifdef __cplusplus
}
#endif

#endif
