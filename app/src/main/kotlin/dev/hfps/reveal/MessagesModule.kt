package dev.hfps.reveal

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.hfps.reveal.designsystem.shell.Toaster
import javax.inject.Singleton

/** One message host for the app: a notice told once survives the activity that asked for it (ADR 0028 A). */
@Module
@InstallIn(SingletonComponent::class)
internal object MessagesModule {
    @Provides
    @Singleton
    fun toaster(): Toaster = Toaster()
}
