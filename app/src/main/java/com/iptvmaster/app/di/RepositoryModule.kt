package com.iptvmaster.app.di

import com.iptvmaster.app.data.repository.CatalogRepositoryImpl
import com.iptvmaster.app.data.repository.EpgRepositoryImpl
import com.iptvmaster.app.data.repository.ProfileRepositoryImpl
import com.iptvmaster.app.data.repository.UserLibraryRepositoryImpl
import com.iptvmaster.app.domain.repository.CatalogRepository
import com.iptvmaster.app.domain.repository.EpgRepository
import com.iptvmaster.app.domain.repository.ProfileRepository
import com.iptvmaster.app.domain.repository.UserLibraryRepository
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
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindEpgRepository(impl: EpgRepositoryImpl): EpgRepository

    @Binds
    @Singleton
    abstract fun bindUserLibraryRepository(impl: UserLibraryRepositoryImpl): UserLibraryRepository
}
