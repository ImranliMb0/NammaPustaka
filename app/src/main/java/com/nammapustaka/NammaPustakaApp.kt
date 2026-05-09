package com.nammapustaka

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class — required entry point for Hilt DI.
 * Annotate with @HiltAndroidApp to trigger Hilt's code generation.
 */
@HiltAndroidApp
class NammaPustakaApp : Application()
