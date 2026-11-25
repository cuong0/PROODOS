package com.example.`data`

import androidx.collection.LongSparseArray
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndex
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.room.util.recursiveFetchLongSparseArray
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import kotlin.Boolean
import kotlin.Double
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ImportOrderDao_Impl(
  __db: RoomDatabase,
) : ImportOrderDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfImportOrder: EntityInsertAdapter<ImportOrder>

  private val __insertAdapterOfImportOrderItem: EntityInsertAdapter<ImportOrderItem>
  init {
    this.__db = __db
    this.__insertAdapterOfImportOrder = object : EntityInsertAdapter<ImportOrder>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `import_orders` (`id`,`timestamp`,`supplierName`,`totalAmount`,`isDraft`,`invoiceImageUri`) VALUES (nullif(?, 0),?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ImportOrder) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.timestamp)
        statement.bindText(3, entity.supplierName)
        statement.bindDouble(4, entity.totalAmount)
        val _tmp: Int = if (entity.isDraft) 1 else 0
        statement.bindLong(5, _tmp.toLong())
        val _tmpInvoiceImageUri: String? = entity.invoiceImageUri
        if (_tmpInvoiceImageUri == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpInvoiceImageUri)
        }
      }
    }
    this.__insertAdapterOfImportOrderItem = object : EntityInsertAdapter<ImportOrderItem>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `import_order_items` (`id`,`importOrderId`,`productId`,`productName`,`quantity`,`importPrice`) VALUES (nullif(?, 0),?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ImportOrderItem) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.importOrderId.toLong())
        statement.bindLong(3, entity.productId.toLong())
        statement.bindText(4, entity.productName)
        statement.bindLong(5, entity.quantity.toLong())
        statement.bindDouble(6, entity.importPrice)
      }
    }
  }

  public override suspend fun insertImportOrder(order: ImportOrder): Long = performSuspending(__db,
      false, true) { _connection ->
    val _result: Long = __insertAdapterOfImportOrder.insertAndReturnId(_connection, order)
    _result
  }

  public override suspend fun insertImportOrders(orders: List<ImportOrder>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfImportOrder.insert(_connection, orders)
  }

  public override suspend fun insertImportOrderItems(items: List<ImportOrderItem>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfImportOrderItem.insert(_connection, items)
  }

  public override fun getAllImportOrders(): Flow<List<ImportOrder>> {
    val _sql: String = "SELECT * FROM import_orders ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("import_orders")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfIsDraft: Int = getColumnIndexOrThrow(_stmt, "isDraft")
        val _columnIndexOfInvoiceImageUri: Int = getColumnIndexOrThrow(_stmt, "invoiceImageUri")
        val _result: MutableList<ImportOrder> = mutableListOf()
        while (_stmt.step()) {
          val _item: ImportOrder
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpIsDraft: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsDraft).toInt()
          _tmpIsDraft = _tmp != 0
          val _tmpInvoiceImageUri: String?
          if (_stmt.isNull(_columnIndexOfInvoiceImageUri)) {
            _tmpInvoiceImageUri = null
          } else {
            _tmpInvoiceImageUri = _stmt.getText(_columnIndexOfInvoiceImageUri)
          }
          _item =
              ImportOrder(_tmpId,_tmpTimestamp,_tmpSupplierName,_tmpTotalAmount,_tmpIsDraft,_tmpInvoiceImageUri)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllImportOrdersList(): List<ImportOrder> {
    val _sql: String = "SELECT * FROM import_orders"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfIsDraft: Int = getColumnIndexOrThrow(_stmt, "isDraft")
        val _columnIndexOfInvoiceImageUri: Int = getColumnIndexOrThrow(_stmt, "invoiceImageUri")
        val _result: MutableList<ImportOrder> = mutableListOf()
        while (_stmt.step()) {
          val _item: ImportOrder
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpIsDraft: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsDraft).toInt()
          _tmpIsDraft = _tmp != 0
          val _tmpInvoiceImageUri: String?
          if (_stmt.isNull(_columnIndexOfInvoiceImageUri)) {
            _tmpInvoiceImageUri = null
          } else {
            _tmpInvoiceImageUri = _stmt.getText(_columnIndexOfInvoiceImageUri)
          }
          _item =
              ImportOrder(_tmpId,_tmpTimestamp,_tmpSupplierName,_tmpTotalAmount,_tmpIsDraft,_tmpInvoiceImageUri)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllImportOrderItemsList(): List<ImportOrderItem> {
    val _sql: String = "SELECT * FROM import_order_items"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfImportOrderId: Int = getColumnIndexOrThrow(_stmt, "importOrderId")
        val _columnIndexOfProductId: Int = getColumnIndexOrThrow(_stmt, "productId")
        val _columnIndexOfProductName: Int = getColumnIndexOrThrow(_stmt, "productName")
        val _columnIndexOfQuantity: Int = getColumnIndexOrThrow(_stmt, "quantity")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _result: MutableList<ImportOrderItem> = mutableListOf()
        while (_stmt.step()) {
          val _item: ImportOrderItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpImportOrderId: Int
          _tmpImportOrderId = _stmt.getLong(_columnIndexOfImportOrderId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item =
              ImportOrderItem(_tmpId,_tmpImportOrderId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpImportPrice)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getAllImportOrdersWithItems(): Flow<List<ImportOrderWithItems>> {
    val _sql: String = "SELECT * FROM import_orders ORDER BY timestamp DESC"
    return createFlow(__db, true, arrayOf("import_order_items", "import_orders")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfIsDraft: Int = getColumnIndexOrThrow(_stmt, "isDraft")
        val _columnIndexOfInvoiceImageUri: Int = getColumnIndexOrThrow(_stmt, "invoiceImageUri")
        val _collectionItems: LongSparseArray<MutableList<ImportOrderItem>> =
            LongSparseArray<MutableList<ImportOrderItem>>()
        while (_stmt.step()) {
          val _tmpKey: Long
          _tmpKey = _stmt.getLong(_columnIndexOfId)
          if (!_collectionItems.containsKey(_tmpKey)) {
            _collectionItems.put(_tmpKey, mutableListOf())
          }
        }
        _stmt.reset()
        __fetchRelationshipimportOrderItemsAscomExampleDataImportOrderItem(_connection,
            _collectionItems)
        val _result: MutableList<ImportOrderWithItems> = mutableListOf()
        while (_stmt.step()) {
          val _item: ImportOrderWithItems
          val _tmpImportOrder: ImportOrder
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpIsDraft: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsDraft).toInt()
          _tmpIsDraft = _tmp != 0
          val _tmpInvoiceImageUri: String?
          if (_stmt.isNull(_columnIndexOfInvoiceImageUri)) {
            _tmpInvoiceImageUri = null
          } else {
            _tmpInvoiceImageUri = _stmt.getText(_columnIndexOfInvoiceImageUri)
          }
          _tmpImportOrder =
              ImportOrder(_tmpId,_tmpTimestamp,_tmpSupplierName,_tmpTotalAmount,_tmpIsDraft,_tmpInvoiceImageUri)
          val _tmpItemsCollection: MutableList<ImportOrderItem>
          val _tmpKey_1: Long
          _tmpKey_1 = _stmt.getLong(_columnIndexOfId)
          _tmpItemsCollection = checkNotNull(_collectionItems.get(_tmpKey_1))
          _item = ImportOrderWithItems(_tmpImportOrder,_tmpItemsCollection)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getImportOrderItemsByOrderId(orderId: Int): List<ImportOrderItem> {
    val _sql: String = "SELECT * FROM import_order_items WHERE importOrderId = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, orderId.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfImportOrderId: Int = getColumnIndexOrThrow(_stmt, "importOrderId")
        val _columnIndexOfProductId: Int = getColumnIndexOrThrow(_stmt, "productId")
        val _columnIndexOfProductName: Int = getColumnIndexOrThrow(_stmt, "productName")
        val _columnIndexOfQuantity: Int = getColumnIndexOrThrow(_stmt, "quantity")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _result: MutableList<ImportOrderItem> = mutableListOf()
        while (_stmt.step()) {
          val _item: ImportOrderItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpImportOrderId: Int
          _tmpImportOrderId = _stmt.getLong(_columnIndexOfImportOrderId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item =
              ImportOrderItem(_tmpId,_tmpImportOrderId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpImportPrice)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteImportOrderById(orderId: Int) {
    val _sql: String = "DELETE FROM import_orders WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, orderId.toLong())
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteImportOrderItemsByOrderId(orderId: Int) {
    val _sql: String = "DELETE FROM import_order_items WHERE importOrderId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, orderId.toLong())
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAllImportOrders() {
    val _sql: String = "DELETE FROM import_orders"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAllImportOrderItems() {
    val _sql: String = "DELETE FROM import_order_items"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  private
      fun __fetchRelationshipimportOrderItemsAscomExampleDataImportOrderItem(_connection: SQLiteConnection,
      _map: LongSparseArray<MutableList<ImportOrderItem>>) {
    if (_map.isEmpty()) {
      return
    }
    if (_map.size() > 999) {
      recursiveFetchLongSparseArray(_map, true) { _tmpMap ->
        __fetchRelationshipimportOrderItemsAscomExampleDataImportOrderItem(_connection, _tmpMap)
      }
      return
    }
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT `id`,`importOrderId`,`productId`,`productName`,`quantity`,`importPrice` FROM `import_order_items` WHERE `importOrderId` IN (")
    val _inputSize: Int = _map.size()
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    val _stmt: SQLiteStatement = _connection.prepare(_sql)
    var _argIndex: Int = 1
    for (i in 0 until _map.size()) {
      val _item: Long = _map.keyAt(i)
      _stmt.bindLong(_argIndex, _item)
      _argIndex++
    }
    try {
      val _itemKeyIndex: Int = getColumnIndex(_stmt, "importOrderId")
      if (_itemKeyIndex == -1) {
        return
      }
      val _columnIndexOfId: Int = 0
      val _columnIndexOfImportOrderId: Int = 1
      val _columnIndexOfProductId: Int = 2
      val _columnIndexOfProductName: Int = 3
      val _columnIndexOfQuantity: Int = 4
      val _columnIndexOfImportPrice: Int = 5
      while (_stmt.step()) {
        val _tmpKey: Long
        _tmpKey = _stmt.getLong(_itemKeyIndex)
        val _tmpRelation: MutableList<ImportOrderItem>? = _map.get(_tmpKey)
        if (_tmpRelation != null) {
          val _item_1: ImportOrderItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpImportOrderId: Int
          _tmpImportOrderId = _stmt.getLong(_columnIndexOfImportOrderId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item_1 =
              ImportOrderItem(_tmpId,_tmpImportOrderId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpImportPrice)
          _tmpRelation.add(_item_1)
        }
      }
    } finally {
      _stmt.close()
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
