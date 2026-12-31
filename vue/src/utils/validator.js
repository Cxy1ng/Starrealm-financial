import { getLocalePrefs, normalizeLocaleCode } from './localePrefs.js';

/**
 * 星界 (Star Realm) 全局密码与表单校验工具
 * 规范：
 * 1. 强密码：8-20 位，必须同时包含大写字母、小写字母、数字和至少一个特殊符号
 * 2. 手机号：中国大陆规范手机号（11位，1开头，第二位3-9）
 * 3. 邮箱：标准规范电子邮件格式
 */

export const PASSWORD_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?`~])[A-Za-z\d!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?`~]{8,20}$/;

export const PHONE_REGEX = /^1[3-9]\d{9}$/;

export const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

const VALIDATOR_MSGS = {
  'zh-CN': {
    pwdEmpty: '请输入密码',
    pwdLength: '密码长度必须为 8-20 位',
    pwdLower: '密码必须包含至少一个小写字母 (a-z)',
    pwdUpper: '密码必须包含至少一个大写字母 (A-Z)',
    pwdDigit: '密码必须包含至少一个数字 (0-9)',
    pwdSpecial: '密码必须包含至少一个特殊符号（如 !@#$%^&* 等）',
    phoneInvalid: '请输入规范的11位手机号（以1开头的有效号段）',
    emailInvalid: '请输入有效的邮箱地址（格式如 user@domain.com）',
  },
  'en-US': {
    pwdEmpty: 'Please enter a password',
    pwdLength: 'Password must be 8–20 characters long',
    pwdLower: 'Include at least one lowercase letter (a-z)',
    pwdUpper: 'Include at least one uppercase letter (A-Z)',
    pwdDigit: 'Include at least one digit (0-9)',
    pwdSpecial: 'Include at least one special character (e.g. !@#$%^&*)',
    phoneInvalid: 'Enter a valid 11-digit mobile number',
    emailInvalid: 'Enter a valid email address (e.g. user@domain.com)',
  },
  'ja-JP': {
    pwdEmpty: 'パスワードを入力してください',
    pwdLength: 'パスワードは8〜20文字で入力してください',
    pwdLower: '小文字 (a-z) を1文字以上含めてください',
    pwdUpper: '大文字 (A-Z) を1文字以上含めてください',
    pwdDigit: '数字 (0-9) を1文字以上含めてください',
    pwdSpecial: '記号 (!@#$%^&* など) を1文字以上含めてください',
    phoneInvalid: '有効な11桁の携帯電話番号を入力してください',
    emailInvalid: '有効なメールアドレスを入力してください（例: user@domain.com）',
  },
  'de-DE': {
    pwdEmpty: 'Bitte Passwort eingeben',
    pwdLength: 'Passwort muss 8–20 Zeichen lang sein',
    pwdLower: 'Mindestens ein Kleinbuchstabe (a-z) erforderlich',
    pwdUpper: 'Mindestens ein Großbuchstabe (A-Z) erforderlich',
    pwdDigit: 'Mindestens eine Ziffer (0-9) erforderlich',
    pwdSpecial: 'Mindestens ein Sonderzeichen (z. B. !@#$%^&*) erforderlich',
    phoneInvalid: 'Bitte gültige 11-stellige Mobilnummer eingeben',
    emailInvalid: 'Bitte gültige E-Mail-Adresse eingeben (z. B. user@domain.com)',
  },
};

function msgSet(locale) {
  return VALIDATOR_MSGS[normalizeLocaleCode(locale || getLocalePrefs().locale)];
}

export function validatePasswordStrength(pwd, locale) {
  const m = msgSet(locale);
  if (!pwd) return { valid: false, message: m.pwdEmpty };
  if (pwd.length < 8 || pwd.length > 20) {
    return { valid: false, message: m.pwdLength };
  }
  if (!/[a-z]/.test(pwd)) {
    return { valid: false, message: m.pwdLower };
  }
  if (!/[A-Z]/.test(pwd)) {
    return { valid: false, message: m.pwdUpper };
  }
  if (!/\d/.test(pwd)) {
    return { valid: false, message: m.pwdDigit };
  }
  if (!/[!@#$%^&*()_+\-=\[\]{};':"\\|,.<>\/?`~]/.test(pwd)) {
    return { valid: false, message: m.pwdSpecial };
  }
  return { valid: true };
}

/**
 * Element Plus 表单校验规则函数：强密码校验
 */
export const validatePasswordRule = (rule, value, callback) => {
  const m = msgSet();
  if (!value) {
    return callback(new Error(m.pwdEmpty));
  }
  const check = validatePasswordStrength(value);
  if (!check.valid) {
    return callback(new Error(check.message));
  }
  callback();
};

/**
 * Element Plus 表单校验规则函数：手机号格式校验
 */
export const validatePhoneRule = (rule, value, callback) => {
  if (!value) {
    return callback(); // 非必填时由 required 规则控制；若填写则校验格式
  }
  if (!PHONE_REGEX.test(value)) {
    return callback(new Error(msgSet().phoneInvalid));
  }
  callback();
};

/**
 * Element Plus 表单校验规则函数：邮箱格式校验
 */
export const validateEmailRule = (rule, value, callback) => {
  if (!value) {
    return callback(); // 非必填时由 required 规则控制；若填写则校验格式
  }
  if (!EMAIL_REGEX.test(value)) {
    return callback(new Error(msgSet().emailInvalid));
  }
  callback();
};

/**
 * 前端生成符合规则的高强度临时密码
 */
export function generateStrongPassword(length = 14) {
  const lowers = 'abcdefghijklmnopqrstuvwxyz';
  const uppers = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
  const digits = '0123456789';
  const specials = '!@#$%^&*()_+-=';

  const randomPick = (chars) => chars[Math.floor(Math.random() * chars.length)];

  let pwd = [
    randomPick(lowers),
    randomPick(uppers),
    randomPick(digits),
    randomPick(specials)
  ];

  const all = lowers + uppers + digits + specials;
  for (let i = 4; i < length; i++) {
    pwd.push(randomPick(all));
  }

  // 洗牌
  for (let i = pwd.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [pwd[i], pwd[j]] = [pwd[j], pwd[i]];
  }

  return pwd.join('');
}
