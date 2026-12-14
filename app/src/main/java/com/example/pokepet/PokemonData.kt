package com.example.pokepet

data class EvolutionStage(
    val stageName: String,
    val englishTitle: String,
    val requiredDays: Int,
    val spriteUrl: String,
    val signatureSkill: String
)

data class PokemonLine(
    val id: String,
    val lineTitle: String,
    val description: String,
    val stages: List<EvolutionStage>
)

object PokemonRepository {
    private fun gif(dexId: Int) =
        "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/versions/generation-v/black-white/animated/$dexId.gif"

    private fun shinyGif(dexId: Int) =
        "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/versions/generation-v/black-white/animated/shiny/$dexId.gif"

    private fun art(dexId: Int) =
        "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$dexId.png"

    val allLines = listOf(
        PokemonLine(
            id = "lucario",
            lineTitle = "波導夥伴",
            description = "她正在陪妳。拖曳可移動，點額頭感應波導。",
            stages = listOf(
                EvolutionStage("利歐路", "Riolu", 0, gif(447), "發勁波導"),
                EvolutionStage("路卡利歐", "Lucario", 3, gif(448), "波導彈")
            )
        ),
        PokemonLine(
            id = "cinderace",
            lineTitle = "活力火兔",
            description = "精力充沛地陪在妳身邊，最喜歡在螢幕上跑跳！",
            stages = listOf(
                EvolutionStage("炎兔兒", "Scorbunny", 0, art(813), "火花衝刺"),
                EvolutionStage("騰蹴小兔", "Raboot", 2, art(814), "二連踢"),
                EvolutionStage("閃焰王牌", "Cinderace", 5, art(815), "火焰球")
            )
        ),
        PokemonLine(
            id = "gardevoir",
            lineTitle = "心靈守護者",
            description = "安靜地感受妳的心情，隨時準備為妳應援。",
            stages = listOf(
                EvolutionStage("拉魯拉絲", "Ralts", 0, gif(280), "念力微光"),
                EvolutionStage("奇魯莉安", "Kirlia", 2, gif(281), "魔法葉"),
                EvolutionStage("沙奈朵", "Gardevoir", 5, gif(282), "精神強念")
            )
        ),
        PokemonLine(
            id = "mew",
            lineTitle = "幻之星光喵",
            description = "輕飄飄地懸浮在螢幕角落，好奇地看著妳的一舉一動。",
            stages = listOf(
                EvolutionStage("夢幻", "Mew", 0, gif(151), "星光守護"),
                EvolutionStage("異色夢幻", "Shiny Mew", 4, shinyGif(151), "幻象星河")
            )
        ),
        PokemonLine(
            id = "milotic",
            lineTitle = "慈愛水精靈",
            description = "從純樸的小魚蛻變為世上最美麗的寶可夢。",
            stages = listOf(
                EvolutionStage("醜醜魚", "Feebas", 0, gif(349), "水濺躍"),
                EvolutionStage("美納斯", "Milotic", 3, gif(350), "水砲祈福")
            )
        )
    )
}
