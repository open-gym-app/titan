package com.titan.core.data.di

import com.titan.core.data.repository.DefaultTemplateCatalogueImpl
import com.titan.core.domain.repository.DefaultTemplateCatalogue
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DefaultTemplateCatalogueModule {

    @Binds
    abstract fun bindDefaultTemplateCatalogue(impl: DefaultTemplateCatalogueImpl): DefaultTemplateCatalogue
}
