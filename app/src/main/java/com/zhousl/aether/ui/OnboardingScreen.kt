package com.zhousl.aether.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import com.zhousl.aether.data.LlmProviderConfig
import com.zhousl.aether.data.pi.PiProviderAuthState

@Composable
fun OnboardingScreen(
    step: OnboardingStep,
    replayMode: Boolean,
    isFetchingModels: Boolean,
    onFetchModels: (LlmProviderConfig, (List<String>) -> Unit) -> Unit,
    onSaveProviderAndFinish: (LlmProviderConfig) -> Unit,
    onStepChanged: (OnboardingStep) -> Unit,
    onSkip: () -> Unit,
    onClose: () -> Unit,
) {
    val formState = rememberProviderFormState(existingConfig = null)

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
        },
        label = "OnboardingStepTransition",
    ) { currentStep ->
        when (currentStep) {
            OnboardingStep.Landing -> OnboardingLandingStep(
                stepIndex = 0,
                stepCount = 2,
                replayMode = replayMode,
                onPrimary = { onStepChanged(OnboardingStep.ProviderSetup) },
                onSecondary = if (replayMode) onClose else onSkip,
                timelineSpec = OnboardingTimelineSpec(
                    activeStep = OnboardingTimelineStep.Welcome,
                    onStepSelected = { target ->
                        when (target) {
                            OnboardingTimelineStep.Welcome -> onStepChanged(OnboardingStep.Landing)
                            else -> onStepChanged(OnboardingStep.ProviderSetup)
                        }
                    },
                ),
            )

            OnboardingStep.ProviderSetup -> SharedProviderOnboardingStep(
                stepIndex = 1,
                stepCount = 2,
                replayMode = replayMode,
                formState = formState,
                isFetchingModels = isFetchingModels,
                onFetchModels = onFetchModels,
                authState = PiProviderAuthState(),
                onStartProviderLogin = { _, _, _, _ -> },
                onSubmitAuthPrompt = { _, _, _ -> },
                onClearAuthState = {},
                onExit = onSkip,
                onClose = onClose,
                onReturnToLanding = { onStepChanged(OnboardingStep.Landing) },
                onComplete = {
                    val config = formState.buildConfig()
                    onSaveProviderAndFinish(config)
                },
                onTimelineStepSelected = { target ->
                    if (target == OnboardingTimelineStep.Welcome) {
                        onStepChanged(OnboardingStep.Landing)
                    }
                },
            )
        }
    }
}
