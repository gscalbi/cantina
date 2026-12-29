package ar.com.cfbc.cantina.feature.games.presentation

class FakeGameStore(
    vararg saved: Pair<String, String>,
) : GameStore {
    private val values = saved.toMap().toMutableMap()

    override fun read(key: String) = values[key]

    override fun write(
        key: String,
        value: String?,
    ) {
        if (value == null) values.remove(key) else values[key] = value
    }
}
