"use client";
import { createContext, useCallback, useContext, useEffect, useMemo, useState, ReactNode } from "react";

export type Lang = "ar" | "en";

const dict = {
  ar: {
    scrollHint: "Scroll To see websites",
    heroTitle: "عالم كريم عمار الرقمي",
    heroText:
      "مشاريع برمجية، متجر منتجات، وتجارب ثلاثية الأبعاد صُنعت بعناية. تصفح أعمالي، اطلب ما يعجبك، وخلّيك على تواصل معي.",
    signIn: "تسجيل الدخول",
    signUp: "إنشاء حساب",
    signOut: "تسجيل الخروج",
    explore: "استكشف",
    helpScroll: "Can you help me scroll?",
    tired: "Phew... it's too heavy!",
    welcomeNew: "أهلًا بيك يا {name}",
    welcomeBack: "أهلًا بعودتك يا صديقي",
    name: "الاسم",
    email: "الإيميل",
    password: "كلمة المرور",
    newPassword: "كلمة المرور الجديدة",
    code: "كود التحقق",
    verify: "تحقق",
    resend: "إعادة إرسال الكود",
    forgot: "نسيت كلمة المرور؟",
    haveAccount: "عندك حساب؟",
    noAccount: "ماعندكش حساب؟",
    send: "إرسال الكود",
    reset: "تغيير كلمة المرور",
    back: "رجوع",
    home: "الرئيسية",
    sound: "الصوت",
    lang: "EN",
    otpSent: "بعتنا كود من 6 أرقام على إيميلك",
    laraSignIn: "ادخل بياناتك وأنا هنا أساعدك!",
    laraSignUp: "حساب جديد؟ اكتب اسمك الأول وكمّل 😄",
    laraBadEmail: "الإيميل شكله غلط يا صديقي، راجعه كده 🧐",
    laraShortPass: "الباسورد لازم 8 حروف على الأقل، خلّيها قوية 💪",
    laraNoName: "نسيت الاسم! محتاجه عشان أرحب بيك 😅",
    laraWrongLogin: "الإيميل أو الباسورد مش مظبوطين، جرّب تاني!",
    laraExists: "الإيميل ده مسجل قبل كده، جرّب تسجل دخول 😉",
    laraOtp: "افتح إيميلك وهات الكود، أنا مستنية!",
    laraBadCode: "الكود غلط أو انتهى، جرّب تاني 🙈",
    laraGood: "تمام كده! 🎉",
    laraForgot: "ولا يهمك، اكتب اسمك وإيميلك ونرجّعلك حسابك",
    laraNameMismatch: "الاسم مش مطابق للإيميل ده، اكتبه زي ما سجلت بالظبط 🤔",
    laraReset: "الكود صح! اختار باسورد جديد وقوي",
    laraDone: "اتغيرت! دلوقتي سجل دخولك 🎉",
    laraBusy: "براحة شوية! حاول كمان شوية 🙏",
    laraErr: "حصلت مشكلة صغيرة، جرّب تاني",
    mailFail: "تعذّر إرسال الكود لإيميلك دلوقتي. جرّب «إعادة الإرسال» بعد شوية.",
    footerRights: "جميع الحقوق محفوظة",
  },
  en: {
    scrollHint: "Scroll To see websites",
    heroTitle: "Kareem Ammar's Digital World",
    heroText:
      "Software projects, a products store and carefully crafted 3D experiences. Browse my work, order what you like, and stay in touch.",
    signIn: "Sign In",
    signUp: "Sign Up",
    signOut: "Sign Out",
    explore: "Explore",
    helpScroll: "Can you help me scroll?",
    tired: "Phew... it's too heavy!",
    welcomeNew: "Welcome, {name}!",
    welcomeBack: "Welcome back, my friend!",
    name: "Name",
    email: "Email",
    password: "Password",
    newPassword: "New password",
    code: "Verification code",
    verify: "Verify",
    resend: "Resend code",
    forgot: "Forgot password?",
    haveAccount: "Already have an account?",
    noAccount: "No account yet?",
    send: "Send code",
    reset: "Change password",
    back: "Back",
    home: "Home",
    sound: "Sound",
    lang: "ع",
    otpSent: "We sent a 6-digit code to your email",
    laraSignIn: "Enter your details, I'm here to help!",
    laraSignUp: "New here? Type your name and continue 😄",
    laraBadEmail: "That email looks off, my friend. Check it 🧐",
    laraShortPass: "Password needs 8+ characters. Make it strong 💪",
    laraNoName: "You forgot your name! I need it to greet you 😅",
    laraWrongLogin: "Email or password is wrong, try again!",
    laraExists: "This email is already registered, try signing in 😉",
    laraOtp: "Check your inbox and grab the code, I'm waiting!",
    laraBadCode: "Wrong or expired code, try again 🙈",
    laraGood: "All good! 🎉",
    laraForgot: "No worries, enter your name and email and we'll get you back in",
    laraNameMismatch: "That name doesn't match this email. Type it exactly as you registered 🤔",
    laraReset: "Code accepted! Pick a strong new password",
    laraDone: "Changed! Now go sign in 🎉",
    laraBusy: "Easy there! Try again in a bit 🙏",
    laraErr: "A tiny problem happened, try again",
    mailFail: "We could not email the code right now. Try \"Resend\" in a moment.",
    footerRights: "All rights reserved",
  },
} as const;

export type Key = keyof (typeof dict)["ar"];

type Ctx = { lang: Lang; setLang: (l: Lang) => void; t: (k: Key, vars?: Record<string, string>) => string };
const I18n = createContext<Ctx>({ lang: "ar", setLang: () => {}, t: (k) => k });

export function I18nProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>("ar");
  useEffect(() => {
    try {
      const saved = localStorage.getItem("kemo_lang") as Lang | null;
      if (saved === "ar" || saved === "en") setLangState(saved);
    } catch {}
  }, []);
  useEffect(() => {
    document.documentElement.lang = lang;
    document.documentElement.dir = lang === "ar" ? "rtl" : "ltr";
  }, [lang]);
  const setLang = useCallback((l: Lang) => {
    setLangState(l);
    try {
      localStorage.setItem("kemo_lang", l);
    } catch {}
  }, []);
  const t = useCallback(
    (k: Key, vars?: Record<string, string>) => {
      let s: string = dict[lang][k] ?? k;
      if (vars) for (const [a, b] of Object.entries(vars)) s = s.replace(`{${a}}`, b);
      return s;
    },
    [lang]
  );
  const value = useMemo(() => ({ lang, setLang, t }), [lang, setLang, t]);
  return <I18n.Provider value={value}>{children}</I18n.Provider>;
}
export const useI18n = () => useContext(I18n);
