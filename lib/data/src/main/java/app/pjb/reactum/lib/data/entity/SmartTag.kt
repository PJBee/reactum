package app.pjb.reactum.lib.data.entity

object SmartTag {
    const val TYPE = "smart"
    const val ID_ALL = -1L
    const val ID_GIFS = -2L

    val ALL  = Tag(id = ID_ALL,  name = "All",  type = TYPE)
    val GIFS = Tag(id = ID_GIFS, name = "GIFs", type = TYPE)
}
