// The RONSM design system (Stitch: ronsm_design_system.md) for the Tailwind CDN. One copy, loaded by every screen.
/** @type {import('tailwindcss').Config} */
globalThis.tailwind = globalThis.tailwind || {};
globalThis.tailwind.config = {
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        'primary': '#173B70',
        'on-primary': '#FFFFFF',
        'secondary-blue': '#245A9B',
        'on-secondary-blue': '#FFFFFF',
        'primary-green': '#198754',
        'on-primary-green': '#FFFFFF',
        'secondary-green': '#2EAD72',
        'on-secondary-green': '#002110',
        'surface': '#F3F7FB',
        'on-surface': '#172B4D',
        'surface-card': '#FFFFFF',
        'on-surface-card': '#172B4D',
        'surface-green': '#EAF7EF',
        'on-surface-green': '#00391F',
        'surface-blue-tint': '#ECF0FF',
        'on-surface-blue-tint': '#042F64',
        'surface-neutral-tint': '#EAF1FF',
        'on-surface-neutral-tint': '#213145',
        'neutral': '#64748B',
        'on-neutral': '#FFFFFF',
        'text-muted': '#505F76',
        'outline': '#CBD5E1',
        'outline-subtle': '#E2E8F0',
        'error': '#BA1A1A',
        'on-error': '#FFFFFF',
        'error-container': '#FFDAD6',
        'on-error-container': '#410002',
      },
      borderRadius: {
        'sm': '6px',
        'DEFAULT': '8px',
        'md': '10px',
        'lg': '12px',
        'xl': '16px',
        'full': '9999px',
      },
      spacing: {
        'gutter-xs': '4px',
        'gutter-sm': '8px',
        'gutter-md': '16px',
        'gutter-lg': '24px',
        'gutter-xl': '32px',
        'section': '32px',
        'page-margin': '24px',
      },
      fontFamily: {
        'headline': ['"Inter"', 'sans-serif'],
        'title': ['"Inter"', 'sans-serif'],
        'body': ['"Inter"', 'sans-serif'],
        'label': ['"Inter"', 'sans-serif'],
        'mono': ['"Spline Sans Mono"', 'monospace'],
      },
      fontSize: {
        'headline-xl': ['28px', { lineHeight: '36px', letterSpacing: '-0.4px', fontWeight: '700' }],
        'headline-lg': ['22px', { lineHeight: '28px', letterSpacing: '-0.25px', fontWeight: '700' }],
        'headline-md': ['18px', { lineHeight: '24px', letterSpacing: '-0.15px', fontWeight: '600' }],
        'title-md': ['16px', { lineHeight: '22px', letterSpacing: '0px', fontWeight: '600' }],
        'title-sm': ['14px', { lineHeight: '20px', letterSpacing: '0px', fontWeight: '600' }],
        'body-lg': ['16px', { lineHeight: '24px', letterSpacing: '0px', fontWeight: '400' }],
        'body-md': ['14px', { lineHeight: '20px', letterSpacing: '0px', fontWeight: '400' }],
        'body-sm': ['13px', { lineHeight: '18px', letterSpacing: '0px', fontWeight: '400' }],
        'label-lg': ['14px', { lineHeight: '20px', letterSpacing: '0px', fontWeight: '600' }],
        'label-md': ['12px', { lineHeight: '16px', letterSpacing: '0.2px', fontWeight: '600' }],
        'label-sm': ['11px', { lineHeight: '14px', letterSpacing: '0.3px', fontWeight: '600' }],
        'mono-sm': ['12px', { lineHeight: '16px', letterSpacing: '0px', fontWeight: '500' }],
      },
      transitionDuration: {
        'state-change': '120ms',
        'surface-enter': '200ms',
        'surface-exit': '150ms',
      },
      transitionDelay: {
        'state-change': '0ms',
        'surface-enter': '0ms',
        'surface-exit': '0ms',
      },
      transitionTimingFunction: {
        'state-change': 'ease-out',
        'surface-enter': 'cubic-bezier(0.2, 0, 0, 1)',
        'surface-exit': 'cubic-bezier(0.3, 0, 1, 1)',
      },
    },
  },
};
if (typeof module !== 'undefined') module.exports = globalThis.tailwind.config;

// The hidden attribute always hides, even an element with a display class such as flex or inline-flex, which would
// otherwise win (Tailwind 4 does the same). The screens hide and show their parts with it.
const hiddenRule = document.createElement('style');
hiddenRule.textContent = '[hidden] { display: none !important; }';
document.head.append(hiddenRule);
