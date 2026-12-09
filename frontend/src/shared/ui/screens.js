// Where the screens are, from the site root (server.js serves src/ there), and which screen each user starts on.

export const SCREENS = Object.freeze({
  studentLogin: '/accounts/pages/student-login/StudentLogin.html',
  adminLogin: '/accounts/pages/admin-login/AdminLogin.html',
  resetPassword: '/accounts/pages/reset-password/ResetPassword.html',
  profileSetup: '/accounts/pages/student-profile-setup/StudentProfileSetup.html',
  myAccount: '/accounts/pages/my-account/MyAccount.html',
  studentDashboard: '/learning/pages/student-dashboard/StudentDashboard.html',
  adminOverview: '/platform/pages/admin-overview/AdminOverview.html',
});

/** Content creators and administrators use the administration screens (SRS 4.2, 4.3). */
export const isStaff = role => role === 'CONTENT_CREATOR' || role === 'ADMINISTRATOR';

export const homeFor = role => (isStaff(role) ? SCREENS.adminOverview : SCREENS.studentDashboard);

/** @param requirement 'staff' for administration screens, 'signed-in' for the students' screens */
export const signInFor = requirement => (requirement === 'staff' ? SCREENS.adminLogin : SCREENS.studentLogin);
