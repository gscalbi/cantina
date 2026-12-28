package ar.com.cfbc.cantina.feature.games.domain

import kotlin.random.Random

enum class Suit { SWORDS, CLUBS, CUPS, COINS }

/** Un naipe de la baraja española. */
sealed interface Card {
    /** [number] va de 1 a 12: 10 es la sota, 11 el caballo y 12 el rey. */
    data class Numbered(
        val number: Int,
        val suit: Suit,
    ) : Card

    /** [id], 1 o 2, distingue a los dos comodines del mazo. */
    data class Joker(
        val id: Int,
    ) : Card
}

enum class Deck(
    val cards: List<Card>,
) {
    /** Truco: sin 8, 9 ni comodines. */
    FORTY(numberedCards(numbers = trucoNumbers)),

    /** Chinchón sin comodines. */
    FORTY_EIGHT(numberedCards(numbers = allNumbers)),

    /** Chinchón con los dos comodines. */
    FIFTY(numberedCards(numbers = allNumbers) + Card.Joker(id = 1) + Card.Joker(id = 2)),
    ;

    /** El servidor pasa un [random] criptográfico: con uno común, las cartas vistas permiten deducir el resto. */
    fun shuffled(random: Random): List<Card> = cards.shuffled(random)
}

private val allNumbers = (1..12).toList()
private val trucoNumbers = allNumbers - setOf(8, 9)

private fun numberedCards(numbers: List<Int>): List<Card> =
    Suit.entries.flatMap { suit -> numbers.map { Card.Numbered(it, suit) } }
