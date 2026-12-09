/** Input the screens can refuse before asking the API, such as a new password typed differently twice. */
export class InputError extends Error {
  constructor(message) {
    super(message);
    this.name = 'InputError';
  }
}
