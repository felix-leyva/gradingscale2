package de.felixlf.gradingscale2.secrets

/** [scripted] answers come first, then whatever key is held. */
internal class FakeKeyProtector(
    override val protection: KeyProtection = KeyProtection.SecretService,
    var key: ByteArray? = null,
    private val acceptsSave: Boolean = true,
    vararg scripted: KeyLookup,
) : KeyProtector {
    private val script = ArrayDeque(scripted.toList())
    var loads = 0
        private set
    var saves = 0
        private set

    override fun load(): KeyLookup {
        loads++
        return script.removeFirstOrNull() ?: key?.let(KeyLookup::Found) ?: KeyLookup.Missing
    }

    override fun save(key: ByteArray): Boolean {
        saves++
        if (acceptsSave) this.key = key
        return acceptsSave
    }
}
