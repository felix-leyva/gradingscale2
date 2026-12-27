package de.felixlf.gradingscale2.entities.sharing

/**
 * A basic list in English, German and Spanish, which the stores ask of an app with public content. A word is here only
 * if it has no common innocent use in any language of Latin script, in school vocabulary, as a surname or as a place:
 * the check does not know the language of a text. So forms are listed one by one, and words like "fag" (Danish: school
 * subject), "slut" (Swedish: end), "negro", "cum", "Fick" or "retard" (French: late) are not.
 */
internal object BlockedWords {
    private val english = """
        fuck fucks fucked fucker fuckers fucking motherfucker motherfuckers shit shits shitty bullshit
        asshole assholes bitch bitches cunt cunts whore whores wanker wankers nigger niggers nigga niggas
        faggot faggots
    """

    private val german = """
        scheiße scheisse scheiß scheiss scheißen scheissen arschloch arschlöcher arschloecher fotze fotzen
        wichser hurensohn hurensöhne hurensoehne schlampe nutte nutten missgeburt ficken gefickt
    """

    private val spanish = """
        puta putas puto putos mierda mierdas pendejo pendejos pendeja pendejas cabrón cabron cabrones cabrona
        maricón maricon maricones gilipollas hijueputa hijoputa joder coño coños chingada chingado chingados
    """

    val all: Set<String> = (english + german + spanish).split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
}
