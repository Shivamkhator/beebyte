package com.BeeByte.app.di

import com.BeeByte.app.core.activity.ActivityCoordinator
import com.BeeByte.app.core.events.FlashlightController
import com.BeeByte.app.core.events.MediaSessionMonitor
import com.BeeByte.app.core.events.NotificationActionStore
import com.BeeByte.app.core.model.ActivityEventSink
import com.BeeByte.app.core.model.FlashlightControllerContract
import com.BeeByte.app.core.model.MediaTransportController
import com.BeeByte.app.core.model.NotificationActionController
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
