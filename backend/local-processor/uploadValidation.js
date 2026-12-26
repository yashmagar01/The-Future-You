// Pure validation, magic-byte sniffing, storage-path ownership, and processing-state helpers.
const fs = require('fs');
const path = require('path');

const DEFAULT_MAX_UPLOAD_BYTES = 50 * 1024 * 1024;
const DEFAULT_MAX_DURATION_SECONDS = 600;

const ALLOWED_MEDIA_EXTENSIONS = new Set([
  '.m4a',
  '.mp4',
  '.aac',
  '.wav',
  '.3gp',
  '.ogg',
  '.webm',
  '.mov',
  '.mkv',
]);

const ALLOWED_MIME_TYPES = new Set([
  'video/mp4',
  'video/webm',
  'video/quicktime',
  'video/3gpp',
  'video/x-matroska',
  'audio/mp4',
  'audio/m4a',
  'audio/x-m4a',
  'audio/aac',
  'audio/x-aac',
  'audio/mp4a-latm',
  'audio/wav',
  'audio/x-wav',
  'audio/wave',
  'audio/ogg',
  'audio/webm',
  'audio/3gpp',
]);

const EXT_TO_FAMILIES = {
  '.mp4': ['isobmff'],
  '.m4a': ['isobmff'],
  '.mov': ['isobmff'],
  '.3gp': ['isobmff'],
  '.aac': ['aac_adts', 'isobmff'],
  '.webm': ['ebml'],
  '.mkv': ['ebml'],
  '.wav': ['wav'],
  '.ogg': ['ogg'],
};

const MIME_TO_FAMILIES = {
  'video/mp4': ['isobmff'],
  'audio/mp4': ['isobmff'],
  'audio/m4a': ['isobmff'],
  'audio/x-m4a': ['isobmff'],
  'audio/mp4a-latm': ['isobmff', 'aac_adts'],
  'video/quicktime': ['isobmff'],
  'video/3gpp': ['isobmff'],
  'audio/3gpp': ['isobmff'],
  'audio/aac': ['aac_adts', 'isobmff'],
  'audio/x-aac': ['aac_adts', 'isobmff'],
  'video/webm': ['ebml'],
  'audio/webm': ['ebml'],
  'video/x-matroska': ['ebml'],
  'audio/wav': ['wav'],
  'audio/x-wav': ['wav'],
  'audio/wave': ['wav'],
  'audio/ogg': ['ogg'],
};

const CLIENT_RECORDING_ID_RE = /^[a-zA-Z0-9._:-]+$/;
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const RETRYABLE_FAILURE_CODES = new Set([
  'DOWNLOAD_FAILED',
  'NETWORK_ERROR',
  'TIMEOUT',
  'WORKER_CRASHED',
  'LEASE_EXPIRED',
  'TRANSIENT_DB_ERROR',
  'STORAGE_UNAVAILABLE',
  'PROCESS_ERROR',
  'WORKER_EXITED',
]);

function normalizeMimeType(mimeType) {
  if (typeof mimeType !== 'string') return '';
  return mimeType.split(';')[0].trim().toLowerCase();
}

function sniffMediaSignature(headerBuffer) {
  if (!headerBuffer || headerBuffer.length < 4) return null;
  const buf = Buffer.isBuffer(headerBuffer) ? headerBuffer : Buffer.from(headerBuffer);

  // WebM / Matroska (EBML header: 1A 45 DF A3)
  if (
    buf.length >= 4 &&
    buf[0] === 0x1a &&
    buf[1] === 0x45 &&
    buf[2] === 0xdf &&
    buf[3] === 0xa3
  ) {
    return 'ebml';
  }

  // OGG (OggS)
  if (
    buf.length >= 4 &&
    buf[0] === 0x4f &&
    buf[1] === 0x67 &&
    buf[2] === 0x67 &&
    buf[3] === 0x53
  ) {
    return 'ogg';
  }

  // WAV (RIFF....WAVE)
  if (
    buf.length >= 12 &&
    buf.toString('ascii', 0, 4) === 'RIFF' &&
    buf.toString('ascii', 8, 12) === 'WAVE'
  ) {
    return 'wav';
  }

  // ISO BMFF: MP4 / M4A / MOV / 3GP ('ftyp' at bytes 4..8)
  if (buf.length >= 8 && buf.toString('ascii', 4, 8) === 'ftyp') {
    return 'isobmff';
  }

  // AAC ADTS syncword (0xFFF0 mask: 0xFF 0xF0)
  if (buf.length >= 2 && buf[0] === 0xff && (buf[1] & 0xf0) === 0xf0) {
    return 'aac_adts';
  }

  return null;
}

function validateClientRecordingId(id) {
  if (id === undefined || id === null || id === '') {
    return { ok: true, value: null };
  }
  if (typeof id !== 'string') {
    return {
      ok: false,
      status: 400,
      code: 'INVALID_CLIENT_RECORDING_ID',
      error: 'clientRecordingId must be a string',
    };
  }
  const trimmed = id.trim();
  if (!trimmed || trimmed.length > 128 || !CLIENT_RECORDING_ID_RE.test(trimmed)) {
    return {
      ok: false,
      status: 400,
      code: 'INVALID_CLIENT_RECORDING_ID',
      error: 'clientRecordingId must be 1-128 characters matching [a-zA-Z0-9._:-]',
    };
  }
  return { ok: true, value: trimmed };
}

function validateUuid(id) {
  return typeof id === 'string' && UUID_RE.test(id.trim());
}

function verifyStorageOwnershipPath(storagePath, userId) {
  if (typeof storagePath !== 'string' || typeof userId !== 'string') return false;
  if (!storagePath || !userId) return false;
  if (userId.includes('/') || userId.includes('\\') || userId.includes('..') || userId.includes('\0')) {
    return false;
  }
  const lowerPath = storagePath.toLowerCase();
  if (
    storagePath.startsWith('/') ||
    storagePath.includes('\\') ||
    storagePath.includes('\0') ||
    storagePath.includes('?') ||
    storagePath.includes('#') ||
    lowerPath.includes('%2e') ||
    lowerPath.includes('%5c')
  ) {
    return false;
  }
  const segments = storagePath.split('/');
  if (segments.length < 2) return false;
  if (segments.some((seg) => !seg || seg === '.' || seg === '..')) return false;
  return segments[0] === userId;
}

function validateUploadMetadata({
  fileName,
  mimeType,
  fileSizeBytes,
  durationSeconds,
  clientRecordingId,
  maxUploadBytes = DEFAULT_MAX_UPLOAD_BYTES,
  maxDurationSeconds = DEFAULT_MAX_DURATION_SECONDS,
} = {}) {
  const clientIdCheck = validateClientRecordingId(clientRecordingId);
  if (!clientIdCheck.ok) return clientIdCheck;

  const size = Number(fileSizeBytes);
  if (!Number.isFinite(size) || size <= 0) {
    return {
      ok: false,
      status: 400,
      code: 'EMPTY_FILE',
      error: 'fileSizeBytes must be greater than 0',
    };
  }
  if (size > maxUploadBytes) {
    return {
      ok: false,
      status: 413,
      code: 'FILE_TOO_LARGE',
      error: `File exceeds maximum allowed size of ${maxUploadBytes} bytes`,
      maxBytes: maxUploadBytes,
    };
  }

  const normalizedExt = path.extname(String(fileName || '').split('?')[0]).toLowerCase();
  if (!ALLOWED_MEDIA_EXTENSIONS.has(normalizedExt)) {
    return {
      ok: false,
      status: 415,
      code: 'UNSUPPORTED_MEDIA_TYPE',
      error: `Unsupported file extension: ${normalizedExt || '(none)'}`,
    };
  }

  const normalizedMime = normalizeMimeType(mimeType);
  if (!ALLOWED_MIME_TYPES.has(normalizedMime)) {
    return {
      ok: false,
      status: 415,
      code: 'UNSUPPORTED_MEDIA_TYPE',
      error: `Unsupported MIME type: ${normalizedMime || '(none)'}`,
    };
  }

  const extFamilies = EXT_TO_FAMILIES[normalizedExt] || [];
  const mimeFamilies = MIME_TO_FAMILIES[normalizedMime] || [];
  const compatible = extFamilies.some((family) => mimeFamilies.includes(family));
  if (!compatible) {
    return {
      ok: false,
      status: 415,
      code: 'MIME_EXTENSION_MISMATCH',
      error: `MIME type ${normalizedMime} does not match extension ${normalizedExt}`,
    };
  }

  let safeDuration = 0;
  if (durationSeconds !== undefined && durationSeconds !== null && durationSeconds !== '') {
    const parsedDuration = Number(durationSeconds);
    if (!Number.isFinite(parsedDuration) || parsedDuration < 0) {
      return {
        ok: false,
        status: 400,
        code: 'INVALID_DURATION',
        error: 'durationSeconds must be a non-negative number',
      };
    }
    if (parsedDuration > maxDurationSeconds) {
      return {
        ok: false,
        status: 422,
        code: 'DURATION_TOO_LONG',
        error: `durationSeconds exceeds maximum allowed duration of ${maxDurationSeconds}s`,
      };
    }
    safeDuration = Math.round(parsedDuration);
  }

  return {
    ok: true,
    normalizedExt,
    normalizedMime,
    durationSeconds: safeDuration,
    clientRecordingId: clientIdCheck.value,
  };
}

function validateHeaderBytes(headerBuffer, declaredMime, ext) {
  if (!headerBuffer || headerBuffer.length === 0) {
    return {
      ok: false,
      status: 400,
      code: 'EMPTY_FILE',
      error: 'Uploaded file is empty',
    };
  }

  const detectedFormat = sniffMediaSignature(headerBuffer);
  if (!detectedFormat) {
    return {
      ok: false,
      status: 415,
      code: 'INVALID_MEDIA_SIGNATURE',
      error: 'File content does not match any supported audio/video container signature',
    };
  }

  const normalizedExt = String(ext || '').toLowerCase();
  const normalizedMime = normalizeMimeType(declaredMime);
  const extFamilies = EXT_TO_FAMILIES[normalizedExt];
  const mimeFamilies = MIME_TO_FAMILIES[normalizedMime];

  if (extFamilies && !extFamilies.includes(detectedFormat)) {
    return {
      ok: false,
      status: 415,
      code: 'INVALID_MEDIA_SIGNATURE',
      error: `File signature (${detectedFormat}) does not match extension ${normalizedExt}`,
    };
  }

  if (mimeFamilies && !mimeFamilies.includes(detectedFormat)) {
    return {
      ok: false,
      status: 415,
      code: 'INVALID_MEDIA_SIGNATURE',
      error: `File signature (${detectedFormat}) does not match MIME type ${normalizedMime}`,
    };
  }

  return { ok: true, detectedFormat };
}

async function validateFileHeader(filePath, declaredMime, ext) {
  let handle = null;
  try {
    handle = await fs.promises.open(filePath, 'r');
    const buffer = Buffer.alloc(32);
    const { bytesRead } = await handle.read(buffer, 0, 32, 0);
    return validateHeaderBytes(buffer.subarray(0, bytesRead), declaredMime, ext);
  } finally {
    if (handle) {
      try { await handle.close(); } catch {}
    }
  }
}

function isRetryableFailureCode(code) {
  if (typeof code !== 'string') return false;
  return RETRYABLE_FAILURE_CODES.has(code.trim().toUpperCase());
}

function deriveProcessingState(row) {
  const status = row?.status;
  if (status === 'pending_upload') return 'awaiting_upload';
  if (status === 'uploaded') return 'queued';
  if (status === 'processing') return 'processing';
  if (status === 'completed') return 'completed';
  if (status === 'failed') {
    const meta = row?.metadata && typeof row.metadata === 'object' ? row.metadata : {};
    const failureCode = row?.failure_code || meta.failure_code || null;
    const attempts = Number(row?.processing_attempts ?? 0);
    const maxAttempts = Math.max(1, Number(row?.max_processing_attempts ?? 3));
    if (isRetryableFailureCode(failureCode) && attempts < maxAttempts) {
      return 'retryable_failure';
    }
    return 'permanent_failure';
  }
  return 'permanent_failure';
}

module.exports = {
  ALLOWED_MEDIA_EXTENSIONS,
  ALLOWED_MIME_TYPES,
  DEFAULT_MAX_UPLOAD_BYTES,
  DEFAULT_MAX_DURATION_SECONDS,
  normalizeMimeType,
  sniffMediaSignature,
  validateUploadMetadata,
  validateClientRecordingId,
  validateUuid,
  verifyStorageOwnershipPath,
  validateHeaderBytes,
  validateFileHeader,
  deriveProcessingState,
  isRetryableFailureCode,
};
