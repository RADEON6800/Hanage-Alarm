package com.hanage.alarm.`data`

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AlarmDao_Impl(
  __db: RoomDatabase,
) : AlarmDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfAlarm: EntityInsertAdapter<Alarm>

  private val __deleteAdapterOfAlarm: EntityDeleteOrUpdateAdapter<Alarm>

  private val __updateAdapterOfAlarm: EntityDeleteOrUpdateAdapter<Alarm>
  init {
    this.__db = __db
    this.__insertAdapterOfAlarm = object : EntityInsertAdapter<Alarm>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `alarms` (`id`,`hour`,`minute`,`daysOfWeekMask`,`enabled`,`label`,`soundUri`,`dismissMethods`,`mathTypes`,`shakeThreshold`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: Alarm) {
        statement.bindLong(1, entity.id)
        statement.bindLong(2, entity.hour.toLong())
        statement.bindLong(3, entity.minute.toLong())
        statement.bindLong(4, entity.daysOfWeekMask.toLong())
        val _tmp: Int = if (entity.enabled) 1 else 0
        statement.bindLong(5, _tmp.toLong())
        statement.bindText(6, entity.label)
        statement.bindText(7, entity.soundUri)
        statement.bindLong(8, entity.dismissMethods.toLong())
        statement.bindLong(9, entity.mathTypes.toLong())
        statement.bindLong(10, entity.shakeThreshold.toLong())
      }
    }
    this.__deleteAdapterOfAlarm = object : EntityDeleteOrUpdateAdapter<Alarm>() {
      protected override fun createQuery(): String = "DELETE FROM `alarms` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Alarm) {
        statement.bindLong(1, entity.id)
      }
    }
    this.__updateAdapterOfAlarm = object : EntityDeleteOrUpdateAdapter<Alarm>() {
      protected override fun createQuery(): String = "UPDATE OR ABORT `alarms` SET `id` = ?,`hour` = ?,`minute` = ?,`daysOfWeekMask` = ?,`enabled` = ?,`label` = ?,`soundUri` = ?,`dismissMethods` = ?,`mathTypes` = ?,`shakeThreshold` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Alarm) {
        statement.bindLong(1, entity.id)
        statement.bindLong(2, entity.hour.toLong())
        statement.bindLong(3, entity.minute.toLong())
        statement.bindLong(4, entity.daysOfWeekMask.toLong())
        val _tmp: Int = if (entity.enabled) 1 else 0
        statement.bindLong(5, _tmp.toLong())
        statement.bindText(6, entity.label)
        statement.bindText(7, entity.soundUri)
        statement.bindLong(8, entity.dismissMethods.toLong())
        statement.bindLong(9, entity.mathTypes.toLong())
        statement.bindLong(10, entity.shakeThreshold.toLong())
        statement.bindLong(11, entity.id)
      }
    }
  }

  public override suspend fun upsert(alarm: Alarm): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfAlarm.insertAndReturnId(_connection, alarm)
    _result
  }

  public override suspend fun delete(alarm: Alarm): Unit = performSuspending(__db, false, true) { _connection ->
    __deleteAdapterOfAlarm.handle(_connection, alarm)
  }

  public override suspend fun update(alarm: Alarm): Unit = performSuspending(__db, false, true) { _connection ->
    __updateAdapterOfAlarm.handle(_connection, alarm)
  }

  public override fun observeAll(): Flow<List<Alarm>> {
    val _sql: String = "SELECT * FROM alarms ORDER BY hour, minute"
    return createFlow(__db, false, arrayOf("alarms")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfHour: Int = getColumnIndexOrThrow(_stmt, "hour")
        val _columnIndexOfMinute: Int = getColumnIndexOrThrow(_stmt, "minute")
        val _columnIndexOfDaysOfWeekMask: Int = getColumnIndexOrThrow(_stmt, "daysOfWeekMask")
        val _columnIndexOfEnabled: Int = getColumnIndexOrThrow(_stmt, "enabled")
        val _columnIndexOfLabel: Int = getColumnIndexOrThrow(_stmt, "label")
        val _columnIndexOfSoundUri: Int = getColumnIndexOrThrow(_stmt, "soundUri")
        val _columnIndexOfDismissMethods: Int = getColumnIndexOrThrow(_stmt, "dismissMethods")
        val _columnIndexOfMathTypes: Int = getColumnIndexOrThrow(_stmt, "mathTypes")
        val _columnIndexOfShakeThreshold: Int = getColumnIndexOrThrow(_stmt, "shakeThreshold")
        val _result: MutableList<Alarm> = mutableListOf()
        while (_stmt.step()) {
          val _item: Alarm
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpHour: Int
          _tmpHour = _stmt.getLong(_columnIndexOfHour).toInt()
          val _tmpMinute: Int
          _tmpMinute = _stmt.getLong(_columnIndexOfMinute).toInt()
          val _tmpDaysOfWeekMask: Int
          _tmpDaysOfWeekMask = _stmt.getLong(_columnIndexOfDaysOfWeekMask).toInt()
          val _tmpEnabled: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfEnabled).toInt()
          _tmpEnabled = _tmp != 0
          val _tmpLabel: String
          _tmpLabel = _stmt.getText(_columnIndexOfLabel)
          val _tmpSoundUri: String
          _tmpSoundUri = _stmt.getText(_columnIndexOfSoundUri)
          val _tmpDismissMethods: Int
          _tmpDismissMethods = _stmt.getLong(_columnIndexOfDismissMethods).toInt()
          val _tmpMathTypes: Int
          _tmpMathTypes = _stmt.getLong(_columnIndexOfMathTypes).toInt()
          val _tmpShakeThreshold: Int
          _tmpShakeThreshold = _stmt.getLong(_columnIndexOfShakeThreshold).toInt()
          _item = Alarm(_tmpId,_tmpHour,_tmpMinute,_tmpDaysOfWeekMask,_tmpEnabled,_tmpLabel,_tmpSoundUri,_tmpDismissMethods,_tmpMathTypes,_tmpShakeThreshold)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllEnabled(): List<Alarm> {
    val _sql: String = "SELECT * FROM alarms WHERE enabled = 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfHour: Int = getColumnIndexOrThrow(_stmt, "hour")
        val _columnIndexOfMinute: Int = getColumnIndexOrThrow(_stmt, "minute")
        val _columnIndexOfDaysOfWeekMask: Int = getColumnIndexOrThrow(_stmt, "daysOfWeekMask")
        val _columnIndexOfEnabled: Int = getColumnIndexOrThrow(_stmt, "enabled")
        val _columnIndexOfLabel: Int = getColumnIndexOrThrow(_stmt, "label")
        val _columnIndexOfSoundUri: Int = getColumnIndexOrThrow(_stmt, "soundUri")
        val _columnIndexOfDismissMethods: Int = getColumnIndexOrThrow(_stmt, "dismissMethods")
        val _columnIndexOfMathTypes: Int = getColumnIndexOrThrow(_stmt, "mathTypes")
        val _columnIndexOfShakeThreshold: Int = getColumnIndexOrThrow(_stmt, "shakeThreshold")
        val _result: MutableList<Alarm> = mutableListOf()
        while (_stmt.step()) {
          val _item: Alarm
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpHour: Int
          _tmpHour = _stmt.getLong(_columnIndexOfHour).toInt()
          val _tmpMinute: Int
          _tmpMinute = _stmt.getLong(_columnIndexOfMinute).toInt()
          val _tmpDaysOfWeekMask: Int
          _tmpDaysOfWeekMask = _stmt.getLong(_columnIndexOfDaysOfWeekMask).toInt()
          val _tmpEnabled: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfEnabled).toInt()
          _tmpEnabled = _tmp != 0
          val _tmpLabel: String
          _tmpLabel = _stmt.getText(_columnIndexOfLabel)
          val _tmpSoundUri: String
          _tmpSoundUri = _stmt.getText(_columnIndexOfSoundUri)
          val _tmpDismissMethods: Int
          _tmpDismissMethods = _stmt.getLong(_columnIndexOfDismissMethods).toInt()
          val _tmpMathTypes: Int
          _tmpMathTypes = _stmt.getLong(_columnIndexOfMathTypes).toInt()
          val _tmpShakeThreshold: Int
          _tmpShakeThreshold = _stmt.getLong(_columnIndexOfShakeThreshold).toInt()
          _item = Alarm(_tmpId,_tmpHour,_tmpMinute,_tmpDaysOfWeekMask,_tmpEnabled,_tmpLabel,_tmpSoundUri,_tmpDismissMethods,_tmpMathTypes,_tmpShakeThreshold)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getById(id: Long): Alarm? {
    val _sql: String = "SELECT * FROM alarms WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfHour: Int = getColumnIndexOrThrow(_stmt, "hour")
        val _columnIndexOfMinute: Int = getColumnIndexOrThrow(_stmt, "minute")
        val _columnIndexOfDaysOfWeekMask: Int = getColumnIndexOrThrow(_stmt, "daysOfWeekMask")
        val _columnIndexOfEnabled: Int = getColumnIndexOrThrow(_stmt, "enabled")
        val _columnIndexOfLabel: Int = getColumnIndexOrThrow(_stmt, "label")
        val _columnIndexOfSoundUri: Int = getColumnIndexOrThrow(_stmt, "soundUri")
        val _columnIndexOfDismissMethods: Int = getColumnIndexOrThrow(_stmt, "dismissMethods")
        val _columnIndexOfMathTypes: Int = getColumnIndexOrThrow(_stmt, "mathTypes")
        val _columnIndexOfShakeThreshold: Int = getColumnIndexOrThrow(_stmt, "shakeThreshold")
        val _result: Alarm?
        if (_stmt.step()) {
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpHour: Int
          _tmpHour = _stmt.getLong(_columnIndexOfHour).toInt()
          val _tmpMinute: Int
          _tmpMinute = _stmt.getLong(_columnIndexOfMinute).toInt()
          val _tmpDaysOfWeekMask: Int
          _tmpDaysOfWeekMask = _stmt.getLong(_columnIndexOfDaysOfWeekMask).toInt()
          val _tmpEnabled: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfEnabled).toInt()
          _tmpEnabled = _tmp != 0
          val _tmpLabel: String
          _tmpLabel = _stmt.getText(_columnIndexOfLabel)
          val _tmpSoundUri: String
          _tmpSoundUri = _stmt.getText(_columnIndexOfSoundUri)
          val _tmpDismissMethods: Int
          _tmpDismissMethods = _stmt.getLong(_columnIndexOfDismissMethods).toInt()
          val _tmpMathTypes: Int
          _tmpMathTypes = _stmt.getLong(_columnIndexOfMathTypes).toInt()
          val _tmpShakeThreshold: Int
          _tmpShakeThreshold = _stmt.getLong(_columnIndexOfShakeThreshold).toInt()
          _result = Alarm(_tmpId,_tmpHour,_tmpMinute,_tmpDaysOfWeekMask,_tmpEnabled,_tmpLabel,_tmpSoundUri,_tmpDismissMethods,_tmpMathTypes,_tmpShakeThreshold)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
