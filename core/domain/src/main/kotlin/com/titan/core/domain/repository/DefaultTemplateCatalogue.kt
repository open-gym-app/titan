package com.titan.core.domain.repository

import com.titan.core.domain.model.DefaultTemplate
import com.titan.core.domain.model.DefaultTemplateName

/** The templates the app ships with, read from where they are defined. */
interface DefaultTemplateCatalogue {

    /** Every default's name, in the order the app defines them, without resolving a single exercise. */
    suspend fun getNames(): List<DefaultTemplateName>

    /**
     * Every default, in the order the app defines them, named as [getNames] names them and with every exercise resolved
     * to its id in this database.
     */
    suspend fun getAll(): List<DefaultTemplate>
}
