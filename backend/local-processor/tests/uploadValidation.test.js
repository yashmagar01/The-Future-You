import fs from 'fs';
import os from 'os';
import path from 'path';
import { afterAll, describe, expect, it } from 'vitest';
import uploadValidation from '../uploadValidation.js';

const {
  DEFAULT_MAX_UPLOAD_BYTES,
  DEFAULT_MAX_DURATION_SECONDS,
  sniffMediaSignature,
  validateUploadMetadata,
  validateClientRecordingId,
  validateUuid,
  verifyStorageOwnershipPath,
  validateHeaderBytes,
  validateFileHeader,
  deriveProcessingState,
  isRetryableFailureCode,
} = uploadValidation;

const MP4_HEADER = Buffer.from([
  0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70,
  0x6d, 0x70, 0x34, 0x32, 0x00, 0x00, 0x00, 0x00,
]);
const WEBM_HEADER = Buffer.from([0x1a, 0x45, 0xdf, 0xa3, 0x9f, 0x42, 0x86, 0x81]);
const WAV_HEADER = Buffer.from('RIFF\x24\x00\x00\x00WAVEfmt ', 'latin1');
const OGG_HEADER = Buffer.from('OggS\x00\x02\x00\x00\x00\x00\x00\x00', 'latin1');
const AAC_ADTS_HEADER = Buffer.from([0xff, 0xf1, 0x50, 0x80, 0x02, 0x00, 0xfc]);

const tempFiles = [];
afterAll(() => {
  for (const file of tempFiles) {
    try {
      if (fs.existsSync(file)) fs.unlinkSync(file);
    } catch {}
  }
});

describe('uploadValidation', () => {
  it('sniffs supported container signatures accurately and rejects unknown bytes', () => {
    expect(sniffMediaSignature(MP4_HEADER)).toBe('isobmff');
    expect(sniffMediaSignature(WEBM_HEADER)).toBe('ebml');
    expect(sniffMediaSignature(WAV_HEADER)).toBe('wav');
    expect(sniffMediaSignature(OGG_HEADER)).toBe('ogg');
    expect(sniffMediaSignature(AAC_ADTS_HEADER)).toBe('aac_adts');
    expect(sniffMediaSignature(Buffer.from('<!DOCTYPE html>'))).toBeNull();
    expect(sniffMediaSignature(Buffer.alloc(2))).toBeNull();
  });

  it('validates upload metadata and enforces size, extension, MIME, duration, and clientRecordingId', () => {
    const ok = validateUploadMetadata({
      fileName: 'clip.webm',
      mimeType: 'video/webm;codecs=vp9,opus',
      fileSizeBytes: 1024,
      durationSeconds: 42.4,
      clientRecordingId: 'rec_2026-12-26:01.a',
    });
    expect(ok).toEqual({
      ok: true,
      normalizedExt: '.webm',
      normalizedMime: 'video/webm',
      durationSeconds: 42,
      clientRecordingId: 'rec_2026-12-26:01.a',
    });

    expect(validateUploadMetadata({
      fileName: 'empty.mp4',
      mimeType: 'video/mp4',
      fileSizeBytes: 0,
    })).toMatchObject({ ok: false, status: 400, code: 'EMPTY_FILE' });

    expect(validateUploadMetadata({
      fileName: 'big.mp4',
      mimeType: 'video/mp4',
      fileSizeBytes: DEFAULT_MAX_UPLOAD_BYTES + 1,
    })).toMatchObject({ ok: false, status: 413, code: 'FILE_TOO_LARGE', maxBytes: DEFAULT_MAX_UPLOAD_BYTES });

    expect(validateUploadMetadata({
      fileName: 'malware.exe',
      mimeType: 'video/mp4',
      fileSizeBytes: 100,
    })).toMatchObject({ ok: false, status: 415, code: 'UNSUPPORTED_MEDIA_TYPE' });

    expect(validateUploadMetadata({
      fileName: 'clip.mp4',
      mimeType: 'text/html',
      fileSizeBytes: 100,
    })).toMatchObject({ ok: false, status: 415, code: 'UNSUPPORTED_MEDIA_TYPE' });

    expect(validateUploadMetadata({
      fileName: 'clip.webm',
      mimeType: 'video/mp4',
      fileSizeBytes: 100,
    })).toMatchObject({ ok: false, status: 415, code: 'MIME_EXTENSION_MISMATCH' });

    expect(validateUploadMetadata({
      fileName: 'clip.mp4',
      mimeType: 'video/mp4',
      fileSizeBytes: 100,
      durationSeconds: -1,
    })).toMatchObject({ ok: false, status: 400, code: 'INVALID_DURATION' });

    expect(validateUploadMetadata({
      fileName: 'clip.mp4',
      mimeType: 'video/mp4',
      fileSizeBytes: 100,
      durationSeconds: DEFAULT_MAX_DURATION_SECONDS + 1,
    })).toMatchObject({ ok: false, status: 422, code: 'DURATION_TOO_LONG' });
  });

  it('validates clientRecordingId and UUID strictly', () => {
    expect(validateClientRecordingId(undefined)).toEqual({ ok: true, value: null });
    expect(validateClientRecordingId('')).toEqual({ ok: true, value: null });
    expect(validateClientRecordingId('   ')).toMatchObject({ ok: false, status: 400 });
    expect(validateClientRecordingId('bad id with spaces')).toMatchObject({ ok: false, status: 400 });
    expect(validateClientRecordingId('a'.repeat(129))).toMatchObject({ ok: false, status: 400 });
    expect(validateClientRecordingId('android:rec-1.2_3')).toEqual({ ok: true, value: 'android:rec-1.2_3' });

    expect(validateUuid('11111111-2222-4333-8444-555555555555')).toBe(true);
    expect(validateUuid('not-a-uuid')).toBe(false);
    expect(validateUuid('')).toBe(false);
  });

  it('blocks traversal, backslashes, and cross-user paths in verifyStorageOwnershipPath', () => {
    expect(verifyStorageOwnershipPath('user-a/123-clip.mp4', 'user-a')).toBe(true);
    expect(verifyStorageOwnershipPath('user-a/sub/clip.webm', 'user-a')).toBe(true);
    expect(verifyStorageOwnershipPath('user-b/clip.mp4', 'user-a')).toBe(false);
    expect(verifyStorageOwnershipPath('user-a/../user-b/clip.mp4', 'user-a')).toBe(false);
    expect(verifyStorageOwnershipPath('user-a\\clip.mp4', 'user-a')).toBe(false);
    expect(verifyStorageOwnershipPath('/user-a/clip.mp4', 'user-a')).toBe(false);
    expect(verifyStorageOwnershipPath('user-a/clip.mp4?token=abc', 'user-a')).toBe(false);
    expect(verifyStorageOwnershipPath('user-a/', 'user-a')).toBe(false);
  });

  it('reads only the first 32 bytes in validateFileHeader and rejects mismatched signatures', async () => {
    const validPath = path.join(os.tmpdir(), `fy-valid-${Date.now()}.m4a`);
    const badPath = path.join(os.tmpdir(), `fy-bad-${Date.now()}.mp4`);
    tempFiles.push(validPath, badPath);

    fs.writeFileSync(validPath, Buffer.concat([MP4_HEADER, Buffer.alloc(128, 0xaa)]));
    fs.writeFileSync(badPath, WEBM_HEADER);

    expect(await validateFileHeader(validPath, 'audio/mp4', '.m4a')).toEqual({
      ok: true,
      detectedFormat: 'isobmff',
    });
    expect(await validateFileHeader(badPath, 'video/mp4', '.mp4')).toMatchObject({
      ok: false,
      status: 415,
      code: 'INVALID_MEDIA_SIGNATURE',
    });
    expect(validateHeaderBytes(Buffer.alloc(0), 'video/mp4', '.mp4')).toMatchObject({
      ok: false,
      status: 400,
      code: 'EMPTY_FILE',
    });
  });

  it('derives processing states and retryability conservatively', () => {
    expect(deriveProcessingState({ status: 'pending_upload' })).toBe('awaiting_upload');
    expect(deriveProcessingState({ status: 'uploaded' })).toBe('queued');
    expect(deriveProcessingState({ status: 'processing' })).toBe('processing');
    expect(deriveProcessingState({ status: 'completed' })).toBe('completed');
    expect(deriveProcessingState({
      status: 'failed',
      failure_code: 'DOWNLOAD_FAILED',
      processing_attempts: 1,
      max_processing_attempts: 3,
    })).toBe('retryable_failure');
    expect(deriveProcessingState({
      status: 'failed',
      failure_code: 'DOWNLOAD_FAILED',
      processing_attempts: 3,
      max_processing_attempts: 3,
    })).toBe('permanent_failure');
    expect(deriveProcessingState({
      status: 'failed',
      failure_code: 'INVALID_STORAGE_PATH',
      processing_attempts: 0,
      max_processing_attempts: 3,
    })).toBe('permanent_failure');

    expect(isRetryableFailureCode('TIMEOUT')).toBe(true);
    expect(isRetryableFailureCode('MAX_RETRIES_EXCEEDED')).toBe(false);
    expect(isRetryableFailureCode(null)).toBe(false);
  });
});
