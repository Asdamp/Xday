package com.asdamp.x_day.repository

import com.asdamp.x_day.database.DateDao
import com.asdamp.x_day.model.DateModel
import com.asdamp.x_day.model.toModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DateRepository @Inject constructor(
    private val dateDao: DateDao,
) {
    fun getAllDates(): Flow<List<DateModel>> =
        dateDao.getAllDates().map { entities -> entities.map { it.toModel() } }

    fun getDateById(id: Int): Flow<DateModel?> =
        dateDao.getDateById(id).map { it?.toModel() }

    suspend fun createDate(model: DateModel): Long =
        dateDao.insert(model.toEntity())

    suspend fun updateDate(model: DateModel) =
        dateDao.update(model.toEntity())

    suspend fun deleteDate(model: DateModel) =
        dateDao.delete(model.toEntity())
}
