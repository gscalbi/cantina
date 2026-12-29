package ar.com.cfbc.cantina.feature.games.presentation

import ar.com.cfbc.cantina.core.designsystem.CardFace
import ar.com.cfbc.cantina.core.designsystem.CardSuit
import ar.com.cfbc.cantina.feature.games.domain.Card
import ar.com.cfbc.cantina.feature.games.domain.Suit

internal fun Card.toCardFace(): CardFace =
    when (this) {
        is Card.Joker -> CardFace.Joker
        is Card.Numbered -> CardFace.Numbered(number, suit.toCardSuit())
    }

private fun Suit.toCardSuit(): CardSuit =
    when (this) {
        Suit.SWORDS -> CardSuit.Swords
        Suit.CLUBS -> CardSuit.Clubs
        Suit.CUPS -> CardSuit.Cups
        Suit.COINS -> CardSuit.Coins
    }
