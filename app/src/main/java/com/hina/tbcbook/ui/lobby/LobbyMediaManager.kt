/**
     * Nạp icon cho nút Formation từ assets/lobby/icons/
     */
    fun loadFormationButtonIcon(context: Context): ImageBitmap? {
        val imageExts = setOf("png", "jpg", "jpeg", "webp")
        val files = runCatching { context.assets.list(BUTTON_ICON_ASSET_DIR)?.toList() }
            .getOrNull()
            .orEmpty()
            .filter { fn -> fn.substringAfterLast('.', "").lowercase() in imageExts }
            .sorted()

        if (files.isEmpty()) return null

        val preferred = files.firstOrNull { fn ->
            val lower = fn.lowercase()
            lower.contains("formation") ||
                lower.contains("squad") ||
                lower.contains("deck") ||
                lower.contains("team") ||
                lower.contains("equip")
        } ?: files.last()

        return runCatching {
            context.assets.open("$BUTTON_ICON_ASSET_DIR/$preferred").use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
