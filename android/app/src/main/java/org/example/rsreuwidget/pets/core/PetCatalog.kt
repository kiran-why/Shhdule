package org.example.rsreuwidget.pets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory

internal data class ExtraPet(val id: Int, val name: String, val key: String, val cell: Int, val cat: Boolean = false, val delay: Long = 130L)

internal val extra_pets = listOf(
	ExtraPet(8, "Tux", "penguin", 32),
	ExtraPet(9, "Nyx", "black_cat", 32, true),
	ExtraPet(10, "Corvus", "crow", 32),
	ExtraPet(11, "Biscuit", "dog", 32, delay = 120L),
	ExtraPet(12, "Moss", "frog", 32, delay = 120L),
	ExtraPet(13, "Athena", "owl", 32),
	ExtraPet(14, "Lilith", "demon_1", 128),
	ExtraPet(17, "Revolutionary Tux", "comrade_tux", 100, delay = 140L),
	ExtraPet(18, "Alucard", "alucard", 128),
	ExtraPet(19, "Goku SSJ", "goku_ssj", 128),
	ExtraPet(20, "Jotaro", "jotaro", 128),
	ExtraPet(21, "Naruto Kyubi", "naruto_kyubi", 128),
	ExtraPet(22, "DIO", "dio", 128),
	ExtraPet(23, "Goku GBA", "goku_gba", 128)
)

internal val cat_names = listOf("Mochi", "Void", "Ginger", "Pixel", "Socks", "Miso", "Ash")



internal fun ExtraPet.load(context: Context, action: String): Bitmap? = runCatching {
	if (id >= custom_pet_start) {
		if (action == "idle") BitmapFactory.decodeFile(custom_pet_file(context, id).absolutePath) else null
	} else context.assets.open("pets/${key}/$action.png").use { BitmapFactory.decodeStream(it) }
}.getOrNull()?.takeIf { it.height == cell && it.width >= cell && it.width % cell == 0 }



private var installed_pets: List<ExtraPet>? = null



internal fun available_extra_pets(context: Context): List<ExtraPet> {
	val built_in = synchronized(extra_pets) {
		installed_pets ?: extra_pets.filter { "idle.png" in context.assets.list("pets/${it.key}").orEmpty() }.also { installed_pets = it }
	}
	return built_in + custom_pets(context)
}


