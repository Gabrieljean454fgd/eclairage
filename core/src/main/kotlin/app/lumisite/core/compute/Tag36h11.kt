package app.lumisite.core.compute

/**
 * Famille de cibles AprilTag « tag36h11 » (36 bits, distance de Hamming minimale 11) : les 102 premiers codes.
 * Table reprise de la bibliothèque AprilTag (tag36h11.c), Copyright (C) 2013-2016 The Regents of The University of Michigan,
 * licence BSD 2 clauses (texte : docs/cibles/LICENCE_APRILTAG.md). Fichier généré, ne pas modifier à la main.
 *
 * Dessin d'une cible : 10 × 10 cases ; anneau blanc (cases 0 et 9), cadre noir (cases 1 et 8), 6 × 6 cases de données (2 à 7).
 * Le bit i du code (poids fort en premier) est à la case ([BIT_X][i], [BIT_Y][i]) comptée depuis le coin du cadre noir ; 1 = blanc.
 * Orientation : celle des cibles LumiSite imprimées (docs/cibles/generer_planche.py, dictionnaire OpenCV DICT_APRILTAG_36h11), soit
 * la table d'origine tournée d'un demi-tour ; les numéros sont les mêmes. Vérifié case par case contre OpenCV pour tous les codes.
 */
object Tag36h11 {
    const val BITS = 36
    /** Cases en travers du cadre noir (bord compris). */
    const val BORDER_CELLS = 8
    /** Cases en travers de la cible, anneau blanc compris. */
    const val TOTAL_CELLS = 10
    val BIT_X = intArrayOf(6, 5, 4, 3, 2, 5, 4, 3, 4, 1, 1, 1, 1, 1, 2, 2, 2, 3, 1, 2, 3, 4, 5, 2, 3, 4, 3, 6, 6, 6, 6, 6, 5, 5, 5, 4)
    val BIT_Y = intArrayOf(6, 6, 6, 6, 6, 5, 5, 5, 4, 6, 5, 4, 3, 2, 5, 4, 3, 4, 1, 1, 1, 1, 1, 2, 2, 2, 3, 1, 2, 3, 4, 5, 2, 3, 4, 3)
    val CODES = longArrayOf(
        0xd7e00984bL, 0xdda664ca7L, 0xdc4a1c821L, 0xe17b470e9L, 0xef91d01b1L, 0xf429cdd73L,
        0x05da29225L, 0x1106cba43L, 0x223bed79dL, 0x21f51213cL, 0x33eb19ca6L, 0x3f76eb0f8L,
        0x469a97414L, 0x45dcfe0b0L, 0x4a6465f72L, 0x51801db96L, 0x5eb946b4eL, 0x68a7cc2ecL,
        0x6f0ba2652L, 0x78765559dL, 0x87b83d129L, 0x86cc4a5c5L, 0x8b64df90fL, 0x9c577b611L,
        0xa3810f2f5L, 0xaf4d75b83L, 0xb59a03fefL, 0xbb1096f85L, 0xd1b92fc76L, 0xd0dd509d2L,
        0xe2cfda160L, 0x2ff497c63L, 0x47240671bL, 0x5047a2e55L, 0x635ca87c7L, 0x691254166L,
        0x68f43d94aL, 0x6ef24bdb6L, 0x8cdd8f886L, 0x9de96b718L, 0xaff6e5a8aL, 0xbae46f029L,
        0xd225b6d59L, 0xdf8ba8c01L, 0xe3744a22fL, 0xfbb59375dL, 0x18a916828L, 0x22f29c1baL,
        0x286887d58L, 0x41392322eL, 0x75d18ecd1L, 0x87c302743L, 0x8c6317ba9L, 0x9e40f36d7L,
        0xc0e5a806aL, 0xcc78cb87cL, 0x12d2f2d01L, 0x379f36a21L, 0x6973f59acL, 0x7789ea9f4L,
        0x8f1c73e84L, 0x8dd287a20L, 0x94a4eee4cL, 0xa455379b5L, 0xa9e92987dL, 0xbd25cb40bL,
        0xbe98d3582L, 0xd3d5972b2L, 0x14c53d7c7L, 0x4f1796936L, 0x4e71fed1aL, 0x66d46fae0L,
        0xa55abb933L, 0xebee1accaL, 0x1ad4ba6a4L, 0x305b17571L, 0x553611351L, 0x59ca62775L,
        0x7819cb6a1L, 0xedb7bc9ebL, 0x5b2694212L, 0x72e12d185L, 0xed6152e2cL, 0x5bcdadbf3L,
        0x78e0aa0c6L, 0xc60a0b909L, 0xef9a34b0dL, 0x398a6621aL, 0xa8a27c944L, 0x4b564304eL,
        0x52902b4e2L, 0x857280b56L, 0xa91b2c84bL, 0xe91df939bL, 0x1fa405f28L, 0x23793ab86L,
        0x68c17729fL, 0x9fbf3b840L, 0x36922413cL, 0x4eb5f946eL, 0x533fe2404L, 0x63de7d35eL,
    )

    /** Vrai si la case (col, row) du cadre (0 à 7) est blanche pour la cible [id]. */
    fun white(id: Int, col: Int, row: Int): Boolean {
        if (col <= 0 || row <= 0 || col >= BORDER_CELLS - 1 || row >= BORDER_CELLS - 1) return false
        for (i in 0 until BITS) if (BIT_X[i] == col && BIT_Y[i] == row) return (CODES[id] shr (BITS - 1 - i)) and 1L == 1L
        return false
    }
}
