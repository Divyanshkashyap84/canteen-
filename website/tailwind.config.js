/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        cream: '#FFF5E3',
        creamDeep: '#F2E5CC',
        forest: '#153F32',
        forestSoft: '#1E5443',
        forestDeep: '#0D2920',
        lime: '#C9F45B',
        limeSoft: '#E2FA9D',
        brandGreen: '#1E6B4F',
        orange: '#E0622E',
        sage: '#DDE9CF',
        ink: '#17231F',
      },
      fontFamily: {
        heading: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', 'sans-serif'],
        serif: ['"Instrument Serif"', 'Georgia', 'serif'],
        sans: ['Inter', '"Plus Jakarta Sans"', 'system-ui', 'sans-serif'],
      },
      borderRadius: {
        card: '24px',
      },
      boxShadow: {
        soft: '0 10px 30px -16px rgba(21, 63, 50, 0.16)',
        float: '0 20px 44px -16px rgba(21, 63, 50, 0.34)',
        lime: '0 8px 24px -10px rgba(201, 244, 91, 0.55)',
      },
    },
  },
  plugins: [],
};
