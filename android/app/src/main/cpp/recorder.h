// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL
// In Arabic: recording the stream as it comes (the game's picture as sent, no re-encoding; its sound as AAC) to an
// MP4 file.

#ifndef CHIAKI_JNI_RECORDER_H
#define CHIAKI_JNI_RECORDER_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/** start recording into [fd] (open for reading and writing); the picture begins at the next key frame */
bool android_chiaki_rec_start(int fd, bool audio);
/** stop; how long the video is (ms), 0 when nothing was written (no key frame came) */
int64_t android_chiaki_rec_stop(void);
/** 0 not recording, 1 waiting for a key frame, 2 recording */
int android_chiaki_rec_state(void);

/** each frame of the picture as it arrives (also while not recording: its headers are kept) */
void android_chiaki_rec_video(const uint8_t *buf, size_t size, bool hevc, int32_t width, int32_t height);
/** the game's sound, interleaved 16 bit */
void android_chiaki_rec_audio(const int16_t *buf, size_t samples_count);
void android_chiaki_rec_audio_settings(uint32_t channels, uint32_t rate);

#ifdef __cplusplus
}
#endif

#endif
