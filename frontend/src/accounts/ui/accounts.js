// Composition root of the accounts screens, loaded by every screen: it builds the use cases on the browser's HTTP
// client, keeps visitors off screens that need a signed-in user, fills the signed-in user into the page (the top
// bar of every screen), and binds whichever account forms the screen has. The binders are tested in
// test/accounts/screens.test.js; this file only joins them to the browser.
import { http, session, navigate } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { signInFor } from '../../shared/ui/screens.js';
import { createAccountsApi } from '../infrastructure/accounts-api.js';
import { createAuthentication } from '../application/authentication.js';
import { createProfile } from '../application/profile.js';
import { createUserAdmin } from '../application/user-admin.js';
import { bindSignIn, bindRegistration, bindResetRequest, bindPasswordReset, bindChangePassword } from './authentication-screens.js';
import { showAccount, bindSignOut, bindDeletionRequest, bindEditProfile, bindProfileSetup } from './profile-screens.js';
import { showDeletionRequests, bindRoleChange, showUsers, bindUserDetails } from './user-admin-screens.js';
import { guard } from './guard.js';

const api = createAccountsApi(http);
const authentication = createAuthentication({ api, session });
const profile = createProfile({ api, session });
const userAdmin = createUserAdmin({ api });
const find = selector => document.querySelector(selector);

const FORMS = {
  'sign-in': bindSignIn,
  register: bindRegistration,
  'reset-request': bindResetRequest,
  'password-reset': bindPasswordReset,
  'change-password': bindChangePassword,
};

async function start() {
  const requirement = document.body.dataset.requires;
  if (requirement && !(await guard(requirement, { authentication, navigate }))) return;

  // A-49: a reset link gives the code; it is taken off the address so it does not stay in the browser's history
  const code = new URLSearchParams(window.location.search).get('code');
  if (code) window.history.replaceState(null, '', window.location.pathname);
  for (const [name, bind] of Object.entries(FORMS)) {
    const form = find(`form[data-form=${name}]`);
    if (form) bind(form, { authentication, navigate, document, code });
  }
  for (const link of document.querySelectorAll('[data-action=sign-out]')) {
    bindSignOut(link, { authentication, navigate, home: signInFor(requirement) });
  }
  const deletion = find('[data-action=request-deletion]');
  if (deletion) {
    bindDeletionRequest(deletion, { profile, navigate, confirm: text => window.confirm(text), alert: text => window.alert(text) });
  }

  const setup = find('form[data-form=profile-setup]');
  if (session.current() && (find('[data-field]') || setup)) {
    const current = await profile.load();
    showAccount(document, current);
    const edit = find('form[data-form=edit-profile]');
    const choices = edit || setup ? await profile.choices() : null;
    if (edit) bindEditProfile(edit, { profile, current, choices, navigate, document });
    if (setup) bindProfileSetup(setup, { profile, choices, current, navigate, document });
  }

  const everyone = find('[data-list=users]');
  if (everyone) showUsers(everyone, await userAdmin.users(), document);
  const one = find('[data-view=user]');
  if (one) await bindUserDetails(one, { userAdmin, id: new URLSearchParams(window.location.search).get('id'), document });
  const waiting = find('[data-list=deletion-requests]');
  if (waiting) showDeletionRequests(waiting, await userAdmin.deletionRequests(), document);
  const roles = find('form[data-form=role-change]');
  if (roles) bindRoleChange(roles, { userAdmin, document });
}

start().catch(error => {
  if (error.status === 401) {
    session.clear();
    if (document.body.dataset.requires) navigate(signInFor(document.body.dataset.requires));
    return;
  }
  showMessage(find('main') ?? document.body, error.message, document);
});
