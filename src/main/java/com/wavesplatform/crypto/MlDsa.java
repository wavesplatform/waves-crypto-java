package com.wavesplatform.crypto;

import org.bouncycastle.crypto.CryptoException;
import org.bouncycastle.crypto.params.MLDSAParameters;
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters;
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters;
import org.bouncycastle.crypto.params.ParametersWithRandom;
import org.bouncycastle.crypto.signers.MLDSASigner;

import java.security.SecureRandom;

/** Pure ML-DSA with the empty context and raw key and signature formats used by Waves. */
public enum MlDsa {
    ML_DSA_44(MLDSAParameters.ml_dsa_44, 1312, 2420),
    ML_DSA_65(MLDSAParameters.ml_dsa_65, 1952, 3309),
    ML_DSA_87(MLDSAParameters.ml_dsa_87, 2592, 4627);

    public static final int SEED_SIZE = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MLDSAParameters parameters;
    public final int publicKeySize;
    public final int signatureSize;

    MlDsa(MLDSAParameters parameters, int publicKeySize, int signatureSize) {
        this.parameters = parameters;
        this.publicKeySize = publicKeySize;
        this.signatureSize = signatureSize;
    }

    /** Generates a fresh 32-byte private key seed for one ML-DSA key pair. */
    public static byte[] generatePrivateKeySeed() {
        byte[] seed = new byte[SEED_SIZE];
        RANDOM.nextBytes(seed);
        return seed;
    }

    private MLDSAPrivateKeyParameters privateKey(byte[] seed) {
        if (seed.length != SEED_SIZE) {
            throw new IllegalArgumentException("ML-DSA private key seed must be exactly 32 bytes");
        }
        // Bouncy Castle can retain the seed array and zero it when the key is destroyed.
        return new MLDSAPrivateKeyParameters(parameters, seed.clone());
    }

    /** Derives the raw public key from the 32-byte private key seed. */
    public byte[] getPublicKey(byte[] privateKeySeed) {
        MLDSAPrivateKeyParameters key = privateKey(privateKeySeed);
        try {
            return key.getPublicKey();
        } finally {
            key.destroy();
        }
    }

    /** Signs the message using the 32-byte private key seed and fresh randomness. */
    public byte[] sign(byte[] privateKeySeed, byte[] message) {
        MLDSAPrivateKeyParameters key = privateKey(privateKeySeed);
        try {
            MLDSASigner signer = new MLDSASigner();
            signer.init(true, new ParametersWithRandom(key, RANDOM));
            signer.update(message, 0, message.length);
            return signer.generateSignature();
        } catch (CryptoException e) {
            throw new IllegalStateException("ML-DSA signing failed", e);
        } finally {
            key.destroy();
        }
    }

    /** Verifies a raw signature using the argument order of Ride's ML-DSA functions. */
    public boolean verify(byte[] message, byte[] signature, byte[] publicKey) {
        if (message == null || signature == null || signature.length != signatureSize
                || publicKey == null || publicKey.length != publicKeySize) {
            return false;
        }
        MLDSASigner verifier = new MLDSASigner();
        verifier.init(false, new MLDSAPublicKeyParameters(parameters, publicKey));
        verifier.update(message, 0, message.length);
        return verifier.verifySignature(signature);
    }
}
