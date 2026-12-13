// Adapter: reads a video's length in the browser before it is uploaded (FR-012: a lesson shows its duration), so
// the person adding a lesson does not have to type it. Only the file's header is read, from memory.

const UNREADABLE = 'This video cannot be read. Choose an MP4 file.';

/**
 * @param document the browser's document
 * @param URL      the browser's URL, which makes a temporary link to the file in memory
 */
export function createVideoDuration({ document, URL }) {
  return file => new Promise((resolve, reject) => {
    const video = document.createElement('video');
    const link = URL.createObjectURL(file);
    video.preload = 'metadata';
    video.onloadedmetadata = () => {
      URL.revokeObjectURL(link);
      if (Number.isFinite(video.duration) && video.duration > 0) resolve(video.duration);
      else reject(new Error(UNREADABLE));
    };
    video.onerror = () => {
      URL.revokeObjectURL(link);
      reject(new Error(UNREADABLE));
    };
    video.src = link;
  });
}
