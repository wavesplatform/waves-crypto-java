package com.wavesplatform.crypto;

import org.bouncycastle.crypto.AsymmetricCipherKeyPair;
import org.bouncycastle.crypto.generators.MLDSAKeyPairGenerator;
import org.bouncycastle.crypto.params.MLDSAKeyGenerationParameters;
import org.bouncycastle.crypto.params.MLDSAParameters;
import org.bouncycastle.crypto.params.MLDSAPrivateKeyParameters;
import org.bouncycastle.crypto.params.MLDSAPublicKeyParameters;
import org.bouncycastle.crypto.params.ParametersWithRandom;
import org.bouncycastle.crypto.signers.MLDSASigner;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.security.SecureRandom;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class TestMlDsa {
    @ParameterizedTest
    @EnumSource(MlDsa.class)
    void interoperatesWithWavesUtilAppAndRide(MlDsa algorithm) throws Exception {
        MLDSAParameters parameters = switch (algorithm) {
            case ML_DSA_44 -> MLDSAParameters.ml_dsa_44;
            case ML_DSA_65 -> MLDSAParameters.ml_dsa_65;
            case ML_DSA_87 -> MLDSAParameters.ml_dsa_87;
        };
        SecureRandom random = new SecureRandom();
        MLDSAKeyPairGenerator generator = new MLDSAKeyPairGenerator();
        generator.init(new MLDSAKeyGenerationParameters(random, parameters));
        AsymmetricCipherKeyPair keys = generator.generateKeyPair();
        byte[] seed = ((MLDSAPrivateKeyParameters) keys.getPrivate()).getSeed();
        byte[] publicKey = ((MLDSAPublicKeyParameters) keys.getPublic()).getEncoded();
        assertThat(algorithm.getPublicKey(seed)).isEqualTo(publicKey);

        byte[] message = {1, 2, 3};
        MLDSASigner signer = new MLDSASigner();
        signer.init(true, new ParametersWithRandom(keys.getPrivate(), random));
        signer.update(message, 0, message.length);
        assertThat(algorithm.verify(message, signer.generateSignature(), publicKey)).isTrue();

        MLDSASigner verifier = new MLDSASigner();
        verifier.init(false, keys.getPublic());
        verifier.update(message, 0, message.length);
        assertThat(verifier.verifySignature(algorithm.sign(seed, message))).isTrue();
    }

    @ParameterizedTest
    @EnumSource(MlDsa.class)
    void verifiesEmptyMessageAndRejectsInvalidInputs(MlDsa algorithm) {
        byte[] seed = MlDsa.generatePrivateKeySeed();
        assertThat(seed).hasSize(32);
        byte[] originalSeed = seed.clone();
        byte[] publicKey = algorithm.getPublicKey(seed);
        byte[] message = {};
        byte[] signature = algorithm.sign(seed, message);
        assertThat(seed).isEqualTo(originalSeed);
        assertThat(algorithm.verify(message, signature, publicKey)).isTrue();
        assertThat(algorithm.verify(new byte[]{1}, signature, publicKey)).isFalse();
        for (int delta : new int[]{-1, 1}) {
            assertThat(algorithm.verify(message, Arrays.copyOf(signature, signature.length + delta), publicKey)).isFalse();
            assertThat(algorithm.verify(message, signature, Arrays.copyOf(publicKey, publicKey.length + delta))).isFalse();
            byte[] invalidSeed = new byte[32 + delta];
            assertThatIllegalArgumentException().isThrownBy(() -> algorithm.getPublicKey(invalidSeed));
            assertThatIllegalArgumentException().isThrownBy(() -> algorithm.sign(invalidSeed, message));
        }
        signature[0] ^= 1;
        assertThat(algorithm.verify(message, signature, publicKey)).isFalse();
    }
}
