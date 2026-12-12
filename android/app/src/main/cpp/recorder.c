// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

#include "recorder.h"

#include <media/NdkMediaCodec.h>
#include <media/NdkMediaFormat.h>
#include <media/NdkMediaMuxer.h>
#include <android/log.h>

#include <pthread.h>
#include <string.h>
#include <time.h>

#define TAG "InArabicRec"
#define HDR_MAX 1024
/** how far into a frame its headers are looked for */
#define SCAN_MAX 4096

static pthread_mutex_t mtx = PTHREAD_MUTEX_INITIALIZER;
static int state = 0; // 0 off, 1 waiting for a key frame, 2 recording
static AMediaMuxer *mux = NULL;
static AMediaCodec *aac = NULL;
static ssize_t vtrack = -1, atrack = -1;
static int64_t t0_us = 0, last_v_us = -1, last_a_us = -1, end_us = 0;
static uint64_t a_frames = 0; // sound frames (one sample a channel) given to the encoder
static uint32_t a_rate = 48000, a_ch = 2;

// the picture's headers (parameter sets) from the last frame that had them, start codes kept
static uint8_t hdr[HDR_MAX];
static size_t hdr_len = 0;
static bool hdr_hevc = false;

static int64_t now_us(void)
{
	struct timespec t;
	clock_gettime(CLOCK_MONOTONIC, &t);
	return (int64_t)t.tv_sec * 1000000 + t.tv_nsec / 1000;
}

/** the next start code at or after [i] (its first byte), and its length */
static size_t next_start(const uint8_t *b, size_t n, size_t i, size_t *code)
{
	for(; i + 3 <= n; i++)
	{
		if(b[i] == 0 && b[i + 1] == 0 && b[i + 2] == 1) { *code = 3; return i; }
		if(i + 4 <= n && b[i] == 0 && b[i + 1] == 0 && b[i + 2] == 0 && b[i + 3] == 1) { *code = 4; return i; }
	}
	*code = 0;
	return n;
}

static int nal_type(uint8_t b, bool hevc) { return hevc ? (b >> 1) & 0x3f : b & 0x1f; }
static bool is_param(int t, bool hevc) { return hevc ? (t >= 32 && t <= 34) : (t == 7 || t == 8); }
static bool is_vcl(int t, bool hevc) { return hevc ? t <= 31 : (t >= 1 && t <= 5); }
static bool is_key(int t, bool hevc) { return hevc ? (t >= 16 && t <= 21) : t == 5; }

/** keep the headers found in a frame */
static void keep(const uint8_t *b, size_t from, size_t to, bool hevc)
{
	if(from == (size_t)-1 || to <= from || to - from > HDR_MAX) return;
	memcpy(hdr, b + from, to - from);
	hdr_len = to - from;
	hdr_hevc = hevc;
}

/** whether the frame is a key frame. Its headers are kept: the console sends them on their own, once, at the start
 * of the stream (and when the picture changes), as a sample with no picture in it (lib videoreceiver.c) */
static bool look(const uint8_t *b, size_t n, bool hevc)
{
	size_t scan = n < SCAN_MAX ? n : SCAN_MAX;
	size_t code, i = next_start(b, scan, 0, &code);
	size_t params_from = (size_t)-1, params_to = 0;
	while(i < scan && code)
	{
		size_t at = i + code;
		if(at >= scan) break;
		int t = nal_type(b[at], hevc);
		size_t c2, next = next_start(b, scan, at, &c2);
		if(is_param(t, hevc))
		{
			if(params_from == (size_t)-1) params_from = i;
			params_to = next;
		}
		else if(is_vcl(t, hevc))
		{
			keep(b, params_from, params_to, hevc);
			return is_key(t, hevc);
		}
		i = next; code = c2;
	}
	// headers only (to the end of the sample: it is short)
	if(n <= SCAN_MAX) keep(b, params_from, params_to, hevc);
	return false;
}

/** the picture's track: its kind, size and headers (H.264: one header in csd-0, the other in csd-1) */
static AMediaFormat *video_format(bool hevc, int32_t w, int32_t h)
{
	AMediaFormat *f = AMediaFormat_new();
	AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, hevc ? "video/hevc" : "video/avc");
	AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_WIDTH, w);
	AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_HEIGHT, h);
	if(hevc)
	{
		AMediaFormat_setBuffer(f, "csd-0", hdr, hdr_len);
		return f;
	}
	uint8_t sps[HDR_MAX], pps[HDR_MAX];
	size_t sps_len = 0, pps_len = 0;
	size_t code, i = next_start(hdr, hdr_len, 0, &code);
	while(i < hdr_len && code)
	{
		size_t c2, next = next_start(hdr, hdr_len, i + code, &c2);
		int t = i + code < hdr_len ? nal_type(hdr[i + code], false) : -1;
		if(t == 7 && sps_len + next - i <= HDR_MAX) { memcpy(sps + sps_len, hdr + i, next - i); sps_len += next - i; }
		if(t == 8 && pps_len + next - i <= HDR_MAX) { memcpy(pps + pps_len, hdr + i, next - i); pps_len += next - i; }
		i = next; code = c2;
	}
	AMediaFormat_setBuffer(f, "csd-0", sps, sps_len);
	AMediaFormat_setBuffer(f, "csd-1", pps, pps_len);
	return f;
}

/** AAC-LC: its two bytes of settings (rate and channels), for the sound's track */
static AMediaFormat *audio_format(void)
{
	static const uint32_t rates[] = { 96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000 };
	int ri = 3;
	for(int k = 0; k < 12; k++) if(rates[k] == a_rate) ri = k;
	uint8_t asc[2] = { (uint8_t)((2 << 3) | (ri >> 1)), (uint8_t)(((ri & 1) << 7) | (a_ch << 3)) };
	AMediaFormat *f = AMediaFormat_new();
	AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, "audio/mp4a-latm");
	AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_SAMPLE_RATE, (int32_t)a_rate);
	AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_CHANNEL_COUNT, (int32_t)a_ch);
	AMediaFormat_setBuffer(f, "csd-0", asc, 2);
	return f;
}

static void close_all(void)
{
	if(aac) { AMediaCodec_stop(aac); AMediaCodec_delete(aac); aac = NULL; }
	if(mux)
	{
		if(state == 2) AMediaMuxer_stop(mux);
		AMediaMuxer_delete(mux);
		mux = NULL;
	}
	vtrack = atrack = -1;
	state = 0;
}

bool android_chiaki_rec_start(int fd, bool audio)
{
	pthread_mutex_lock(&mtx);
	close_all();
	mux = AMediaMuxer_new(fd, AMEDIAMUXER_OUTPUT_FORMAT_MPEG_4);
	if(!mux) { pthread_mutex_unlock(&mtx); return false; }
	if(audio)
	{
		aac = AMediaCodec_createEncoderByType("audio/mp4a-latm");
		if(aac)
		{
			AMediaFormat *f = AMediaFormat_new();
			AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, "audio/mp4a-latm");
			AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_SAMPLE_RATE, (int32_t)a_rate);
			AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_CHANNEL_COUNT, (int32_t)a_ch);
			AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_AAC_PROFILE, 2);
			AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_BIT_RATE, 192000);
			AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_MAX_INPUT_SIZE, 32768);
			if(AMediaCodec_configure(aac, f, NULL, NULL, AMEDIACODEC_CONFIGURE_FLAG_ENCODE) != AMEDIA_OK || AMediaCodec_start(aac) != AMEDIA_OK)
			{
				__android_log_print(ANDROID_LOG_WARN, TAG, "AAC encoder failed: recording without sound");
				AMediaCodec_delete(aac);
				aac = NULL;
			}
			AMediaFormat_delete(f);
		}
	}
	state = 1;
	pthread_mutex_unlock(&mtx);
	return true;
}

int64_t android_chiaki_rec_stop(void)
{
	pthread_mutex_lock(&mtx);
	int64_t ms = state == 2 ? (end_us - t0_us) / 1000 + 1 : 0;
	close_all();
	pthread_mutex_unlock(&mtx);
	return ms;
}

int android_chiaki_rec_state(void)
{
	pthread_mutex_lock(&mtx);
	int s = state;
	pthread_mutex_unlock(&mtx);
	return s;
}

void android_chiaki_rec_video(const uint8_t *buf, size_t size, bool hevc, int32_t width, int32_t height)
{
	pthread_mutex_lock(&mtx);
	bool key = look(buf, size, hevc);
	if(state == 1 && key && hdr_len > 0 && hdr_hevc == hevc)
	{
		AMediaFormat *vf = video_format(hevc, width, height);
		vtrack = AMediaMuxer_addTrack(mux, vf);
		AMediaFormat_delete(vf);
		if(aac)
		{
			AMediaFormat *af = audio_format();
			atrack = AMediaMuxer_addTrack(mux, af);
			AMediaFormat_delete(af);
		}
		if(vtrack < 0 || (aac && atrack < 0) || AMediaMuxer_start(mux) != AMEDIA_OK)
		{
			__android_log_print(ANDROID_LOG_ERROR, TAG, "muxer would not start");
			close_all();
			pthread_mutex_unlock(&mtx);
			return;
		}
		state = 2;
		t0_us = now_us();
		last_v_us = last_a_us = -1;
		a_frames = 0;
	}
	if(state == 2)
	{
		int64_t t = now_us() - t0_us;
		if(t <= last_v_us) t = last_v_us + 1;
		last_v_us = t;
		end_us = t0_us + t;
		AMediaCodecBufferInfo info = { 0, (int32_t)size, t, key ? 1 /* key frame */ : 0 };
		AMediaMuxer_writeSampleData(mux, (size_t)vtrack, buf, &info);
	}
	pthread_mutex_unlock(&mtx);
}

void android_chiaki_rec_audio_settings(uint32_t channels, uint32_t rate)
{
	pthread_mutex_lock(&mtx);
	if(state == 0) { a_ch = channels ? channels : 2; a_rate = rate ? rate : 48000; }
	pthread_mutex_unlock(&mtx);
}

void android_chiaki_rec_audio(const int16_t *buf, size_t samples_count)
{
	pthread_mutex_lock(&mtx);
	if(state != 2 || !aac) { pthread_mutex_unlock(&mtx); return; }
	ssize_t in = AMediaCodec_dequeueInputBuffer(aac, 0);
	if(in >= 0)
	{
		size_t cap;
		uint8_t *dst = AMediaCodec_getInputBuffer(aac, (size_t)in, &cap);
		size_t bytes = samples_count * sizeof(int16_t);
		if(bytes > cap) bytes = cap - cap % (sizeof(int16_t) * a_ch);
		memcpy(dst, buf, bytes);
		int64_t pts = (int64_t)(a_frames * 1000000 / a_rate);
		AMediaCodec_queueInputBuffer(aac, (size_t)in, 0, bytes, (uint64_t)pts, 0);
		a_frames += bytes / (sizeof(int16_t) * a_ch);
	}
	for(;;)
	{
		AMediaCodecBufferInfo info;
		ssize_t out = AMediaCodec_dequeueOutputBuffer(aac, &info, 0);
		if(out < 0)
		{
			if(out == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED || out == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) continue;
			break; // nothing more yet
		}
		size_t cap;
		uint8_t *data = AMediaCodec_getOutputBuffer(aac, (size_t)out, &cap);
		if(data && info.size > 0 && !(info.flags & AMEDIACODEC_BUFFER_FLAG_CODEC_CONFIG) && info.presentationTimeUs > last_a_us)
		{
			last_a_us = info.presentationTimeUs;
			AMediaMuxer_writeSampleData(mux, (size_t)atrack, data + info.offset, &info);
		}
		AMediaCodec_releaseOutputBuffer(aac, (size_t)out, false);
	}
	pthread_mutex_unlock(&mtx);
}
