package org.shadowice.flocke.andotp;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyPairGeneratorSpi;
import java.security.KeyStore;
import java.security.KeyStoreSpi;
import java.security.Provider;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.spec.AlgorithmParameterSpec;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;

/** The JVM has no "AndroidKeyStore": this one holds a single RSA key pair in memory, which is all andOTP uses. */
public class FakeAndroidKeyStore extends Provider {
    private static KeyPair pair = null;

    private FakeAndroidKeyStore() {
        super("AndroidKeyStore", 1.0, "In-memory KeyStore for tests");
        put("KeyStore.AndroidKeyStore", Store.class.getName());
        put("KeyPairGenerator.RSA", Generator.class.getName());
    }

    static void install() {
        Security.removeProvider("AndroidKeyStore");
        Security.addProvider(new FakeAndroidKeyStore());
    }

    public static class Generator extends KeyPairGeneratorSpi {
        @Override public void initialize(int keysize, SecureRandom random) {}
        @Override public void initialize(AlgorithmParameterSpec params, SecureRandom random) {}

        @Override
        public KeyPair generateKeyPair() {
            try {
                for (Provider provider : Security.getProviders("KeyPairGenerator.RSA")) {
                    if (!(provider instanceof FakeAndroidKeyStore)) {
                        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA", provider);
                        generator.initialize(2048);
                        pair = generator.generateKeyPair();
                        return pair;
                    }
                }
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            throw new IllegalStateException("No RSA provider");
        }
    }

    public static class Store extends KeyStoreSpi {
        @Override
        public KeyStore.Entry engineGetEntry(String alias, KeyStore.ProtectionParameter param) {
            return pair == null ? null : new KeyStore.PrivateKeyEntry(pair.getPrivate(), new Certificate[] { new FakeCertificate(pair.getPublic()) });
        }

        @Override public boolean engineContainsAlias(String alias) { return pair != null; }
        @Override public void engineDeleteEntry(String alias) { pair = null; }
        @Override public void engineLoad(InputStream stream, char[] password) {}
        @Override public void engineStore(OutputStream stream, char[] password) {}
        @Override public Key engineGetKey(String alias, char[] password) { return pair == null ? null : pair.getPrivate(); }
        @Override public Certificate[] engineGetCertificateChain(String alias) { return null; }
        @Override public Certificate engineGetCertificate(String alias) { return null; }
        @Override public Date engineGetCreationDate(String alias) { return new Date(); }
        @Override public void engineSetKeyEntry(String alias, Key key, char[] password, Certificate[] chain) {}
        @Override public void engineSetKeyEntry(String alias, byte[] key, Certificate[] chain) {}
        @Override public void engineSetCertificateEntry(String alias, Certificate cert) {}
        @Override public Enumeration<String> engineAliases() { return Collections.emptyEnumeration(); }
        @Override public int engineSize() { return pair == null ? 0 : 1; }
        @Override public boolean engineIsKeyEntry(String alias) { return pair != null; }
        @Override public boolean engineIsCertificateEntry(String alias) { return false; }
        @Override public String engineGetCertificateAlias(Certificate cert) { return null; }
    }

    /** Only carries the public key. */
    private static class FakeCertificate extends Certificate {
        private final PublicKey key;

        FakeCertificate(PublicKey key) {
            super("X.509");
            this.key = key;
        }

        @Override public byte[] getEncoded() { return key.getEncoded(); }
        @Override public void verify(PublicKey key) {}
        @Override public void verify(PublicKey key, String provider) {}
        @Override public String toString() { return "FakeCertificate"; }
        @Override public PublicKey getPublicKey() { return key; }
    }
}
