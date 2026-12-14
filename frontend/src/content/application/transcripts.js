// Use case: a lesson's transcript (FR-017), a WebVTT file (A-37) read through a short-lived signed link and shown
// as lines with the time each is said.

const TIMING = /^(?:(\d+):)?(\d{2}):(\d{2})\.\d{3}\s+-->/;

/** 14:20, or 1:02:03 past the hour; the design writes 00:15 for the first seconds. */
function clockOf(seconds) {
  const two = number => String(number).padStart(2, '0');
  const [hours, minutes, rest] = [Math.floor(seconds / 3600), Math.floor((seconds % 3600) / 60), seconds % 60];
  return hours ? `${hours}:${two(minutes)}:${two(rest)}` : `${two(minutes)}:${two(rest)}`;
}

/** The lines of a WebVTT file: each cue's start and its text, voice and style tags removed; notes are skipped. */
export function cuesOf(vtt) {
  const cues = [];
  for (const block of vtt.replace(/\r/g, '').split(/\n{2,}/)) {
    const lines = block.split('\n').filter(Boolean);
    const timing = lines.findIndex(line => TIMING.test(line));
    if (timing < 0) continue;
    const [, hours = '0', minutes, seconds] = lines[timing].match(TIMING);
    const at = Number(hours) * 3600 + Number(minutes) * 60 + Number(seconds);
    const text = lines.slice(timing + 1).map(line => line.replace(/<[^>]*>/g, '').trim()).join(' ').trim();
    if (text) cues.push({ at: clockOf(at), seconds: at, text });
  }
  return cues;
}

/**
 * @param catalogue content/application/catalogue.js, for the lesson's title and place
 * @param fetchText reads a signed link as text
 */
export function createTranscripts({ api, catalogue, fetchText }) {
  return {
    /** The lesson's title and place, the transcript's lines and link; lines are null when there is no transcript. */
    async load(id) {
      const lesson = await catalogue.lesson(id);
      const shown = { id, title: lesson.title, place: [lesson.subject, lesson.level].filter(Boolean).join(' • ') };
      let link;
      try {
        link = await api.transcript(id);
      } catch (error) {
        if (error.status === 404) return { ...shown, cues: null, url: null };
        throw error;
      }
      return { ...shown, cues: cuesOf(await fetchText(link.url)), url: link.url };
    },
  };
}
