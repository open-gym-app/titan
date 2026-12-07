package com.titan.core.data.db.projection

import androidx.room.ColumnInfo

/**
 * How many past body measurements sharing them with Health Connect could send, produced by
 * [com.titan.core.data.db.dao.BodyMeasurementDao.countToShare].
 *
 * @property withWeight the entries holding a weight.
 * @property withBodyFat the entries holding a body fat.
 * @property withEither the entries holding one or both.
 */
data class MeasurementsToShareRow(
    @ColumnInfo(name = "with_weight")
    val withWeight: Int,
    @ColumnInfo(name = "with_body_fat")
    val withBodyFat: Int,
    @ColumnInfo(name = "with_either")
    val withEither: Int,
)
