package com.example.documed.di

import com.example.documed.data.repository.mock.*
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
        impl: MockAuthRepository
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindTenantRepository(
        impl: MockTenantRepository
    ): TenantRepository

    @Binds
    @Singleton
    abstract fun bindClientRepository(
        impl: MockClientRepository
    ): ClientRepository

    @Binds
    @Singleton
    abstract fun bindEvolutionRepository(
        impl: MockEvolutionRepository
    ): EvolutionRepository

    @Binds
    @Singleton
    abstract fun bindPaymentRepository(
        impl: MockPaymentRepository
    ): PaymentRepository

    @Binds
    @Singleton
    abstract fun bindAccountRepository(
        impl: MockAccountRepository
    ): AccountRepository

    @Binds
    @Singleton
    abstract fun bindAppointmentRepository(
        impl: MockAppointmentRepository
    ): AppointmentRepository

    @Binds
    @Singleton
    abstract fun bindStorageRepository(
        impl: MockStorageRepository
    ): StorageRepository
}
