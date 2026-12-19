package com.titan.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One dated set of body measurements: weight in milligrams, circumferences in millimetres, body fat in tenths of a
 * percent.
 */
@Entity(
    tableName = "body_measurement",
    indices = [Index("created_at")],
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "weight")
    val weight: Long? = null,
    @ColumnInfo(name = "neck")
    val neck: Int? = null,
    @ColumnInfo(name = "shoulders")
    val shoulders: Int? = null,
    @ColumnInfo(name = "chest")
    val chest: Int? = null,
    @ColumnInfo(name = "waist")
    val waist: Int? = null,
    @ColumnInfo(name = "hips")
    val hips: Int? = null,
    @ColumnInfo(name = "arm")
    val arm: Int? = null,
    @ColumnInfo(name = "forearm")
    val forearm: Int? = null,
    @ColumnInfo(name = "thigh")
    val thigh: Int? = null,
    @ColumnInfo(name = "calf")
    val calf: Int? = null,
    @ColumnInfo(name = "body_fat")
    val bodyFat: Int? = null,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "from_health_connect", defaultValue = "0")
    val fromHealthConnect: Boolean = false,
)
