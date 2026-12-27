package de.felixlf.gradingscale2.entities.sharing

/**
 * A basic list in English, German and Spanish, which the stores ask of an app with public content. The check does not
 * know the language of a text, so a word is left out when it is ordinary in another language of Latin script, in school
 * vocabulary or as a surname: "fag" (Danish: school subject), "slut" (Swedish: end), "negro", "cum", "Fick",
 * "retard" (French: late), "puta" (Croatian: times; Latin: think), "Wichser" and "Joder" (surnames). A few strong words
 * stay although they have rare innocent uses. Forms are listed one by one.
 */
internal object BlockedWords {
    private val english = """
        fuck fucked fucker fuckers fucking motherfucker motherfuckers shit shits shitty bullshit
        asshole assholes bitch bitches cunt cunts whore whores wanker wankers nigger niggers nigga niggas
        faggot faggots
    """

    private val german = """
        scheiße scheisse scheiß scheiss scheißen scheissen arschloch arschlöcher arschloecher fotze fotzen
        hurensohn hurensöhne hurensoehne schlampe nutten missgeburt ficken gefickt
    """

    private val spanish = """
        mierda mierdas pendejo pendejos pendeja pendejas cabrón cabron cabrones cabrona
        maricón maricones gilipollas hijueputa hijoputa coño coños chingada chingado chingados
    """

    val all: Set<String> = (english + german + spanish).split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
}
