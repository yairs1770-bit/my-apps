package il.shopsearch.app;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Checks the settings code against a slow hash, so the code itself appears nowhere. */
final class Lock {
    static boolean opens(String code) {
        try {
            byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(code.toCharArray(), "il.shopsearch.app".getBytes("UTF-8"), 300000, 256)).getEncoded();
            StringBuilder s = new StringBuilder();
            for (byte b : h) s.append(String.format(java.util.Locale.ROOT, "%02x", b));
            return s.toString().equals(BuildConfig.CODE);
        } catch (Exception e) { return false; }
    }
}
