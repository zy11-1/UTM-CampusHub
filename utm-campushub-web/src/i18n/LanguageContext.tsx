import React, { createContext, useContext, useState } from 'react';
import { Globe } from 'lucide-react';
import { Lang, translations, TranslationSchema } from './translations';

interface LanguageContextType {
    lang: Lang;
    setLang: (lang: Lang) => void;
    t: TranslationSchema;
}

const STORAGE_KEY = 'campushub_lang';

const LanguageContext = createContext<LanguageContextType | undefined>(undefined);

export const LanguageProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
    const [lang, setLangState] = useState<Lang>(() => {
        const saved = localStorage.getItem(STORAGE_KEY);
        if (saved === 'en' || saved === 'ms' || saved === 'zh') {
            return saved;
        }
        return 'en';
    });

    const setLang = (nextLang: Lang) => {
        setLangState(nextLang);
        localStorage.setItem(STORAGE_KEY, nextLang);
    };

    return (
        <LanguageContext.Provider value={{ lang, setLang, t: translations[lang] }}>
            {children}
        </LanguageContext.Provider>
    );
};

export const useI18n = () => {
    const ctx = useContext(LanguageContext);
    if (!ctx) throw new Error('useI18n must be used inside LanguageProvider');
    return ctx;
};

export const LanguageSwitcher: React.FC<{ variant?: 'light' | 'dark' }> = ({ variant = 'light' }) => {
    const { lang, setLang } = useI18n();

    const options: { code: Lang; label: string }[] = [
        { code: 'en', label: 'EN' },
        { code: 'ms', label: 'BM' },
        { code: 'zh', label: '中文' },
    ];

    const isDark = variant === 'dark';

    return (
        <div
            className={`inline-flex items-center gap-1 rounded-xl border p-1 text-xs ${
                isDark
                    ? 'border-white/15 bg-white/10 text-slate-200'
                    : 'border-slate-200 bg-slate-100 text-slate-600'
            }`}
        >
            <Globe className={`ml-1.5 h-3.5 w-3.5 ${isDark ? 'text-rose-300' : 'text-rose-800'}`} />
            {options.map((opt) => {
                const active = lang === opt.code;
                return (
                    <button
                        key={opt.code}
                        type="button"
                        onClick={() => setLang(opt.code)}
                        className={`rounded-lg px-2 py-1 font-semibold transition ${
                            active
                                ? 'bg-rose-900 text-white shadow-sm'
                                : isDark
                                    ? 'text-slate-200 hover:bg-white/10'
                                    : 'text-slate-600 hover:text-slate-900'
                        }`}
                    >
                        {opt.label}
                    </button>
                );
            })}
        </div>
    );
};