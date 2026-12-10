package edu.umd.geoguessr.model

/** Model event contract. Controllers implement it in a named GameHandler class. */
interface GameListener {
    fun onGameChanged()
}
