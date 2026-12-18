package com.hanage.alarm.`data`

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class CustomSoundDao_Impl(
  __db: RoomDatabase,
) : CustomSoundDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfCustomSound: EntityInsertAdapter<CustomSound>
  init {
    this.__db = __db
    this.__insertAdapterOfCustomSound = object : EntityInsertAdapter<CustomSound>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `custom_sounds` (`id`,`uri`,`displayName`) VALUES (nullif(?, 0),?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: CustomSound) {
        statement.bindLong(1, entity.id)
        statement.bindText(2, entity.uri)
        statement.bindText(3, entity.displayName)
      }
    }
  }

  public override suspend fun insert(sound: CustomSound): Long = performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfCustomSound.insertAndReturnId(_connection, sound)
    _result
  }

  public override fun observeAll(): Flow<List<CustomSound>> {
    val _sql: String = "SELECT * FROM custom_sounds ORDER BY id DESC"
    return createFlow(__db, false, arrayOf("custom_sounds")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfUri: Int = getColumnIndexOrThrow(_stmt, "uri")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "displayName")
        val _result: MutableList<CustomSound> = mutableListOf()
        while (_stmt.step()) {
          val _item: CustomSound
          val _tmpId: Long
          _tmpId = _stmt.getLong(_columnIndexOfId)
          val _tmpUri: String
          _tmpUri = _stmt.getText(_columnIndexOfUri)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          _item = CustomSound(_tmpId,_tmpUri,_tmpDisplayName)
          _result.add(_item)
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
