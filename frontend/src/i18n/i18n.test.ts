import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import i18n, { setLanguage } from './index';

const STORAGE_KEY = 'rts-lang';

describe('i18n bootstrap', () => {
  beforeEach(() => {
    localStorage.removeItem(STORAGE_KEY);
  });

  afterEach(() => {
    // Deja el singleton en un idioma conocido para no filtrar estado entre tests.
    void i18n.changeLanguage('es');
    localStorage.removeItem(STORAGE_KEY);
  });

  it('changes i18n.language and persists it to localStorage on setLanguage', () => {
    setLanguage('en');

    expect(i18n.language).toBe('en');
    expect(localStorage.getItem(STORAGE_KEY)).toBe('en');
  });

  it('updates document.documentElement.lang on setLanguage', () => {
    setLanguage('fr');

    expect(document.documentElement.lang).toBe('fr');
  });

  it('resolves a key present in all three locales to a different string per language', () => {
    setLanguage('es');
    const es = i18n.t('login.title', { ns: 'common' });

    setLanguage('en');
    const en = i18n.t('login.title', { ns: 'common' });

    setLanguage('fr');
    const fr = i18n.t('login.title', { ns: 'common' });

    expect(es).not.toBe(en);
    expect(en).not.toBe(fr);
    expect(es).not.toBe(fr);
    expect(es).toBe('Iniciar Sesión');
    expect(en).toBe('Sign In');
    expect(fr).toBe('Se connecter');
  });
});
