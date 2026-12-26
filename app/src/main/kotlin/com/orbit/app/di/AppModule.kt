package com.orbit.app.di

import com.orbit.app.core.activity.ActivityCoordinator
import com.orbit.app.core.events.FlashlightController
import com.orbit.app.core.events.MediaSessionMonitor
import com.orbit.app.core.events.NotificationActionStore
import com.orbit.app.core.model.ActivityEventSink
import com.orbit.app.core.model.FlashlightControllerContract
import com.orbit.app.core.model.MediaTransportController
import com.orbit.app.core.model.NotificationActionController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideActivityCoordinator(): ActivityCoordinator = ActivityCoordinator()

    @Provides
    @Singleton
    fun provideActivityEventSink(coordinator: ActivityCoordinator): ActivityEventSink = coordinator

    @Provides
    @Singleton
    fun provideMediaTransportController(monitor: MediaSessionMonitor): MediaTransportController =
        monitor

    @Provides
    @Singleton
    fun provideFlashlightControllerContract(
        controller: FlashlightController
    ): FlashlightControllerContract = controller

    @Provides
    @Singleton
    fun provideNotificationActionController(
        store: NotificationActionStore
    ): NotificationActionController = store
}
