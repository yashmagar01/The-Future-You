package com.yash.futureyou.di

import com.yash.futureyou.BuildConfig
import com.yash.futureyou.data.remote.AudioRecorderController
import com.yash.futureyou.data.remote.AudioRecorderManager
import com.yash.futureyou.data.remote.AuthSessionProvider
import com.yash.futureyou.data.remote.DataStoreAuthSessionManager
import com.yash.futureyou.data.remote.FutureYouApiService
import com.yash.futureyou.data.remote.SupabaseAuthApi
import com.yash.futureyou.data.remote.SupabaseProgressApi
import com.yash.futureyou.data.repository.ProgressSyncScheduler
import com.yash.futureyou.data.repository.RecordingSyncScheduler
import com.yash.futureyou.data.repository.WorkManagerProgressSyncScheduler
import com.yash.futureyou.data.repository.WorkManagerRecordingSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    @Named("baseOkHttp")
    fun provideBaseOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideSupabaseAuthApi(@Named("baseOkHttp") okHttpClient: OkHttpClient): SupabaseAuthApi {
        val placeholderBase = "https://placeholder.supabase.co/"
        return Retrofit.Builder()
            .baseUrl(placeholderBase)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SupabaseAuthApi::class.java)
    }

    @Provides
    @Singleton
    fun provideSupabaseProgressApi(@Named("baseOkHttp") okHttpClient: OkHttpClient): SupabaseProgressApi {
        val placeholderBase = "https://placeholder.supabase.co/"
        return Retrofit.Builder()
            .baseUrl(placeholderBase)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SupabaseProgressApi::class.java)
    }

    @Provides
    @Singleton
    fun provideApiOkHttpClient(
        @Named("baseOkHttp") baseClient: OkHttpClient,
        authSessionProvider: AuthSessionProvider
    ): OkHttpClient {
        val dynamicHostInterceptor = Interceptor { chain ->
            val request = chain.request()
            val activeBase = authSessionProvider.getActiveBaseUrl().toHttpUrlOrNull()
            val nextRequest = if (activeBase != null && BuildConfig.DEBUG) {
                val rebuiltUrl = request.url.newBuilder()
                    .scheme(activeBase.scheme)
                    .host(activeBase.host)
                    .port(activeBase.port)
                    .build()
                request.newBuilder().url(rebuiltUrl).build()
            } else {
                request
            }
            chain.proceed(nextRequest)
        }
        return baseClient.newBuilder()
            .addInterceptor(dynamicHostInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideFutureYouApiService(retrofit: Retrofit): FutureYouApiService {
        return retrofit.create(FutureYouApiService::class.java)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthBindingsModule {
    @Binds
    @Singleton
    abstract fun bindAuthSessionProvider(impl: DataStoreAuthSessionManager): AuthSessionProvider

    @Binds
    @Singleton
    abstract fun bindRecordingSyncScheduler(impl: WorkManagerRecordingSyncScheduler): RecordingSyncScheduler

    @Binds
    @Singleton
    abstract fun bindProgressSyncScheduler(impl: WorkManagerProgressSyncScheduler): ProgressSyncScheduler

    @Binds
    @Singleton
    abstract fun bindAudioRecorderController(impl: AudioRecorderManager): AudioRecorderController
}
