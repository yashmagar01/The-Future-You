package com.thefutureyou.app.di

import android.content.Context
import androidx.datastore.preferences.PreferencesDataStoreFactory
import androidx.datastore.preferences.preferencesDataStore
import com.google.dagger.Module
import com.google.dagger.Provides
import com.thefutureyou.app.data.local.DataStorePreferencesRepository
import com.thefutureyou.app.data.local.PreferencesRepository
import com.thefutureyou.app.sound.SoundManager
import com.thefutureyou.app.sound.ComposeSoundSystem
import com.thefutureyou.app.sound.SoundSystem
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context) =
        context.preferencesDataStore("tfy_preferences")
    
    @Provides
    @Singleton
    fun providePreferencesRepository(dataStore: androidx.datastore.preferences.PreferencesDataStore) =
        DataStorePreferencesRepository(dataStore) as PreferencesRepository
    
    @Provides
    @Singleton
    fun provideSoundManager(@ApplicationContext context: Context): SoundManager =
        SoundManager(context)
    
    @Provides
    @Singleton
    fun provideSoundSystem(soundManager: SoundManager): SoundSystem =
        ComposeSoundSystem(soundManager)
}