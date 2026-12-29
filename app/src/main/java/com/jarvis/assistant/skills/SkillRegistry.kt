package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration

/**
 * Central registry for all Jarvis skills.
 * Adding a new feature in Phases 3–7 only requires creating a skill file
 * and adding one line to the list below.
 */
class SkillRegistry(
    val skills: List<JarvisSkill>
) {
    fun findByToolName(toolName: String): JarvisSkill? {
        return skills.firstOrNull { it.toolName == toolName }
    }

    fun functionDeclarations(): List<FunctionDeclaration> {
        return skills.mapNotNull { it.functionDeclaration() }
    }
}
