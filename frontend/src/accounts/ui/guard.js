// Keeps visitors and students off the screens that are not theirs. The API checks every request anyway
// (FR-009); this only saves people from screens that would refuse them.
import { homeFor, isStaff, signInFor } from '../../shared/ui/screens.js';

/** @param requirement 'signed-in' or 'staff'. Gives the current user, or null after sending them elsewhere. */
export async function guard(requirement, { authentication, navigate }) {
  const user = await authentication.currentUser();
  if (!user) {
    navigate(signInFor(requirement));
    return null;
  }
  if (requirement === 'staff' && !isStaff(user.role)) {
    navigate(homeFor(user.role));
    return null;
  }
  return user;
}
