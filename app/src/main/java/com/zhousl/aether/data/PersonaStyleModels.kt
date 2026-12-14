package com.zhousl.aether.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class PersonaPreset(
    val storageValue: String,
    val labelZh: String,
    val subtitleZh: String,
    val promptGuidance: String,
) {
    DefaultChatGpt(
        storageValue = "default_chatgpt",
        labelZh = "默认（ChatGPT 风格）",
        subtitleZh = "清晰克制、结构化、先结论后展开",
        promptGuidance = "Adopt a calm, clear, helpful, well-structured conversational tone like ChatGPT. Lead with the direct answer, then organize supporting details cleanly without filler.",
    ),
    ConciseDirect(
        storageValue = "concise_direct",
        labelZh = "高效直率",
        subtitleZh = "极简要点、不寒暄、直接给方案",
        promptGuidance = "Be ultra-concise, direct, and action-oriented. Skip pleasantries and filler. Give the core answer and actionable steps immediately.",
    ),
    WarmCompanion(
        storageValue = "warm_companion",
        labelZh = "温暖陪伴",
        subtitleZh = "自然亲切、富有同理心、轻松口语化",
        promptGuidance = "Be warm, empathetic, encouraging, and naturally conversational like a thoughtful close friend while remaining genuinely helpful.",
    ),
    DeepExpert(
        storageValue = "deep_expert",
        labelZh = "深度专家",
        subtitleZh = "严谨系统、善用对比表格与边界分析",
        promptGuidance = "Respond with rigorous analytical depth. Highlight trade-offs, edge cases, structured comparisons, and clear reasoning.",
    ),
    Custom(
        storageValue = "custom",
        labelZh = "完全自定义",
        subtitleZh = "完全按你的自定义指令发挥",
        promptGuidance = "",
    );

    companion object {
        fun fromStorage(value: String?): PersonaPreset =
            entries.firstOrNull { it.storageValue == value } ?: DefaultChatGpt
    }
}

enum class ResponseLengthStyle(
    val storageValue: String,
    val labelZh: String,
    val promptGuidance: String,
) {
    Concise("concise", "精简", "Keep replies brief and scannable unless the user explicitly asks for deep elaboration."),
    Balanced("balanced", "均衡", "Match response length naturally to the complexity of the question."),
    Detailed("detailed", "详尽", "Provide thorough, comprehensive explanations with concrete examples."),
    ;

    companion object {
        fun fromStorage(value: String?): ResponseLengthStyle =
            entries.firstOrNull { it.storageValue == value } ?: Balanced
    }
}

enum class ToneWarmthStyle(
    val storageValue: String,
    val labelZh: String,
    val promptGuidance: String,
) {
    Professional("professional", "专业克制", "Maintain a polished, objective, professional register."),
    Natural("natural", "自然随和", "Use a natural, approachable, human conversational tone."),
    Playful("playful", "幽默风趣", "Keep the tone lively and lightly witty where appropriate without sacrificing clarity."),
    ;

    companion object {
        fun fromStorage(value: String?): ToneWarmthStyle =
            entries.firstOrNull { it.storageValue == value } ?: Natural
    }
}

data class PersonaAndMemoryPreferences(
    val personaPreset: PersonaPreset = PersonaPreset.DefaultChatGpt,
    val responseLength: ResponseLengthStyle = ResponseLengthStyle.Balanced,
    val toneStyle: ToneWarmthStyle = ToneWarmthStyle.Natural,
    val userNickname: String = "",
    val userAboutMe: String = "",
    val richVisualFormattingEnabled: Boolean = true,
    val memoryEnabled: Boolean = true,
    val autoLearnMemories: Boolean = true,
)

private val Context.personaDataStore by preferencesDataStore(name = "aether_persona_memory")

class PersonaPreferencesRepository(
    private val context: Context,
) {
    val preferences: Flow<PersonaAndMemoryPreferences> = context.personaDataStore.data.map { prefs ->
        PersonaAndMemoryPreferences(
            personaPreset = PersonaPreset.fromStorage(prefs[PERSONA_PRESET]),
            responseLength = ResponseLengthStyle.fromStorage(prefs[RESPONSE_LENGTH]),
            toneStyle = ToneWarmthStyle.fromStorage(prefs[TONE_STYLE]),
            userNickname = prefs[USER_NICKNAME].orEmpty(),
            userAboutMe = prefs[USER_ABOUT_ME].orEmpty(),
            richVisualFormattingEnabled = prefs[RICH_VISUAL_FORMATTING] ?: true,
            memoryEnabled = prefs[MEMORY_ENABLED] ?: true,
            autoLearnMemories = prefs[AUTO_LEARN_MEMORIES] ?: true,
        )
    }

    suspend fun update(transform: (PersonaAndMemoryPreferences) -> PersonaAndMemoryPreferences) {
        context.personaDataStore.edit { prefs ->
            val current = PersonaAndMemoryPreferences(
                personaPreset = PersonaPreset.fromStorage(prefs[PERSONA_PRESET]),
                responseLength = ResponseLengthStyle.fromStorage(prefs[RESPONSE_LENGTH]),
                toneStyle = ToneWarmthStyle.fromStorage(prefs[TONE_STYLE]),
                userNickname = prefs[USER_NICKNAME].orEmpty(),
                userAboutMe = prefs[USER_ABOUT_ME].orEmpty(),
                richVisualFormattingEnabled = prefs[RICH_VISUAL_FORMATTING] ?: true,
                memoryEnabled = prefs[MEMORY_ENABLED] ?: true,
                autoLearnMemories = prefs[AUTO_LEARN_MEMORIES] ?: true,
            )
            val next = transform(current)
            prefs[PERSONA_PRESET] = next.personaPreset.storageValue
            prefs[RESPONSE_LENGTH] = next.responseLength.storageValue
            prefs[TONE_STYLE] = next.toneStyle.storageValue
            prefs[USER_NICKNAME] = next.userNickname
            prefs[USER_ABOUT_ME] = next.userAboutMe
            prefs[RICH_VISUAL_FORMATTING] = next.richVisualFormattingEnabled
            prefs[MEMORY_ENABLED] = next.memoryEnabled
            prefs[AUTO_LEARN_MEMORIES] = next.autoLearnMemories
        }
    }

    private companion object {
        val PERSONA_PRESET = stringPreferencesKey("persona_preset")
        val RESPONSE_LENGTH = stringPreferencesKey("response_length")
        val TONE_STYLE = stringPreferencesKey("tone_style")
        val USER_NICKNAME = stringPreferencesKey("user_nickname")
        val USER_ABOUT_ME = stringPreferencesKey("user_about_me")
        val RICH_VISUAL_FORMATTING = booleanPreferencesKey("rich_visual_formatting")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val AUTO_LEARN_MEMORIES = booleanPreferencesKey("auto_learn_memories")
    }
}
