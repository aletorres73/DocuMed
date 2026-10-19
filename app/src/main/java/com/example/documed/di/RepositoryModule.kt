package com.example.documed.di

import com.example.documed.data.repository.firebase.*
import com.example.documed.domain.repository.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: FirebaseAuthRepository
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindTenantRepository(
        impl: FirebaseTenantRepository
    ): TenantRepository

    @Binds
    @Singleton
    abstract fun bindClientRepository(
        impl: FirebaseClientRepository
    ): ClientRepository

    @Binds
    @Singleton
    abstract fun bindEvolutionRepository(
        impl: FirebaseEvolutionRepository
    ): EvolutionRepository

    @Binds
    @Singleton
    abstract fun bindPaymentRepository(
        impl: FirebasePaymentRepository
    ): PaymentRepository

    @Binds
    @Singleton
    abstract fun bindAccountRepository(
        impl: FirebaseAccountRepository
    ): AccountRepository

    @Binds
    @Singleton
    abstract fun bindAppointmentRepository(
        impl: FirebaseAppointmentRepository
    ): AppointmentRepository

    @Binds
    @Singleton
    abstract fun bindStorageRepository(
        impl: FirebaseStorageRepository
    ): StorageRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(
        impl: FirebaseUserRepository
    ): UserRepository

    @Binds
    @Singleton
    abstract fun bindSubscriptionRepository(
        impl: FirebaseSubscriptionRepository
    ): SubscriptionRepository

    @Binds
    @Singleton
    abstract fun bindAppUpdateRepository(
        impl: FirebaseAppUpdateRepository
    ): AppUpdateRepository
}
