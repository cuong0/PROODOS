package com.example.`data`

import androidx.collection.LongSparseArray
import androidx.room.EntityDeleteOrUpdateAdapter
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
public class InvoiceDao_Impl(
  __db: RoomDatabase,
) : InvoiceDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfInvoice: EntityInsertAdapter<Invoice>

  private val __insertAdapterOfInvoiceItem: EntityInsertAdapter<InvoiceItem>

  private val __deleteAdapterOfInvoiceItem: EntityDeleteOrUpdateAdapter<InvoiceItem>

  private val __updateAdapterOfInvoice: EntityDeleteOrUpdateAdapter<Invoice>

  private val __updateAdapterOfInvoiceItem: EntityDeleteOrUpdateAdapter<InvoiceItem>
  init {
    this.__db = __db
    this.__insertAdapterOfInvoice = object : EntityInsertAdapter<Invoice>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `invoices` (`id`,`timestamp`,`storeName`,`totalAmount`,`profit`,`customerName`,`customerPhone`) VALUES (nullif(?, 0),?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: Invoice) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.timestamp)
        statement.bindText(3, entity.storeName)
        statement.bindDouble(4, entity.totalAmount)
        statement.bindDouble(5, entity.profit)
        val _tmpCustomerName: String? = entity.customerName
        if (_tmpCustomerName == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpCustomerName)
        }
        val _tmpCustomerPhone: String? = entity.customerPhone
        if (_tmpCustomerPhone == null) {
          statement.bindNull(7)
        } else {
          statement.bindText(7, _tmpCustomerPhone)
        }
      }
    }
    this.__insertAdapterOfInvoiceItem = object : EntityInsertAdapter<InvoiceItem>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `invoice_items` (`id`,`invoiceId`,`productId`,`productName`,`quantity`,`sellPrice`,`importPrice`) VALUES (nullif(?, 0),?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: InvoiceItem) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.invoiceId.toLong())
        statement.bindLong(3, entity.productId.toLong())
        statement.bindText(4, entity.productName)
        statement.bindLong(5, entity.quantity.toLong())
        statement.bindDouble(6, entity.sellPrice)
        statement.bindDouble(7, entity.importPrice)
      }
    }
    this.__deleteAdapterOfInvoiceItem = object : EntityDeleteOrUpdateAdapter<InvoiceItem>() {
      protected override fun createQuery(): String = "DELETE FROM `invoice_items` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: InvoiceItem) {
        statement.bindLong(1, entity.id.toLong())
      }
    }
    this.__updateAdapterOfInvoice = object : EntityDeleteOrUpdateAdapter<Invoice>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `invoices` SET `id` = ?,`timestamp` = ?,`storeName` = ?,`totalAmount` = ?,`profit` = ?,`customerName` = ?,`customerPhone` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Invoice) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.timestamp)
        statement.bindText(3, entity.storeName)
        statement.bindDouble(4, entity.totalAmount)
        statement.bindDouble(5, entity.profit)
        val _tmpCustomerName: String? = entity.customerName
        if (_tmpCustomerName == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpCustomerName)
        }
        val _tmpCustomerPhone: String? = entity.customerPhone
        if (_tmpCustomerPhone == null) {
          statement.bindNull(7)
        } else {
          statement.bindText(7, _tmpCustomerPhone)
        }
        statement.bindLong(8, entity.id.toLong())
      }
    }
    this.__updateAdapterOfInvoiceItem = object : EntityDeleteOrUpdateAdapter<InvoiceItem>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `invoice_items` SET `id` = ?,`invoiceId` = ?,`productId` = ?,`productName` = ?,`quantity` = ?,`sellPrice` = ?,`importPrice` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: InvoiceItem) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindLong(2, entity.invoiceId.toLong())
        statement.bindLong(3, entity.productId.toLong())
        statement.bindText(4, entity.productName)
        statement.bindLong(5, entity.quantity.toLong())
        statement.bindDouble(6, entity.sellPrice)
        statement.bindDouble(7, entity.importPrice)
        statement.bindLong(8, entity.id.toLong())
      }
    }
  }

  public override suspend fun insertInvoice(invoice: Invoice): Long = performSuspending(__db, false,
      true) { _connection ->
    val _result: Long = __insertAdapterOfInvoice.insertAndReturnId(_connection, invoice)
    _result
  }

  public override suspend fun insertInvoices(invoices: List<Invoice>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfInvoice.insert(_connection, invoices)
  }

  public override suspend fun insertInvoiceItem(item: InvoiceItem): Long = performSuspending(__db,
      false, true) { _connection ->
    val _result: Long = __insertAdapterOfInvoiceItem.insertAndReturnId(_connection, item)
    _result
  }

  public override suspend fun insertInvoiceItems(items: List<InvoiceItem>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfInvoiceItem.insert(_connection, items)
  }

  public override suspend fun deleteInvoiceItem(item: InvoiceItem): Unit = performSuspending(__db,
      false, true) { _connection ->
    __deleteAdapterOfInvoiceItem.handle(_connection, item)
  }

  public override suspend fun updateInvoice(invoice: Invoice): Unit = performSuspending(__db, false,
      true) { _connection ->
    __updateAdapterOfInvoice.handle(_connection, invoice)
  }

  public override suspend fun updateInvoiceItem(item: InvoiceItem): Unit = performSuspending(__db,
      false, true) { _connection ->
    __updateAdapterOfInvoiceItem.handle(_connection, item)
  }

  public override fun getAllInvoices(): Flow<List<Invoice>> {
    val _sql: String = "SELECT * FROM invoices ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("invoices")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfStoreName: Int = getColumnIndexOrThrow(_stmt, "storeName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfProfit: Int = getColumnIndexOrThrow(_stmt, "profit")
        val _columnIndexOfCustomerName: Int = getColumnIndexOrThrow(_stmt, "customerName")
        val _columnIndexOfCustomerPhone: Int = getColumnIndexOrThrow(_stmt, "customerPhone")
        val _result: MutableList<Invoice> = mutableListOf()
        while (_stmt.step()) {
          val _item: Invoice
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpStoreName: String
          _tmpStoreName = _stmt.getText(_columnIndexOfStoreName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpProfit: Double
          _tmpProfit = _stmt.getDouble(_columnIndexOfProfit)
          val _tmpCustomerName: String?
          if (_stmt.isNull(_columnIndexOfCustomerName)) {
            _tmpCustomerName = null
          } else {
            _tmpCustomerName = _stmt.getText(_columnIndexOfCustomerName)
          }
          val _tmpCustomerPhone: String?
          if (_stmt.isNull(_columnIndexOfCustomerPhone)) {
            _tmpCustomerPhone = null
          } else {
            _tmpCustomerPhone = _stmt.getText(_columnIndexOfCustomerPhone)
          }
          _item =
              Invoice(_tmpId,_tmpTimestamp,_tmpStoreName,_tmpTotalAmount,_tmpProfit,_tmpCustomerName,_tmpCustomerPhone)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getAllInvoicesWithItems(): Flow<List<InvoiceWithItems>> {
    val _sql: String = "SELECT * FROM invoices ORDER BY timestamp DESC"
    return createFlow(__db, true, arrayOf("invoice_items", "invoices")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfStoreName: Int = getColumnIndexOrThrow(_stmt, "storeName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfProfit: Int = getColumnIndexOrThrow(_stmt, "profit")
        val _columnIndexOfCustomerName: Int = getColumnIndexOrThrow(_stmt, "customerName")
        val _columnIndexOfCustomerPhone: Int = getColumnIndexOrThrow(_stmt, "customerPhone")
        val _collectionItems: LongSparseArray<MutableList<InvoiceItem>> =
            LongSparseArray<MutableList<InvoiceItem>>()
        while (_stmt.step()) {
          val _tmpKey: Long
          _tmpKey = _stmt.getLong(_columnIndexOfId)
          if (!_collectionItems.containsKey(_tmpKey)) {
            _collectionItems.put(_tmpKey, mutableListOf())
          }
        }
        _stmt.reset()
        __fetchRelationshipinvoiceItemsAscomExampleDataInvoiceItem(_connection, _collectionItems)
        val _result: MutableList<InvoiceWithItems> = mutableListOf()
        while (_stmt.step()) {
          val _item: InvoiceWithItems
          val _tmpInvoice: Invoice
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpStoreName: String
          _tmpStoreName = _stmt.getText(_columnIndexOfStoreName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpProfit: Double
          _tmpProfit = _stmt.getDouble(_columnIndexOfProfit)
          val _tmpCustomerName: String?
          if (_stmt.isNull(_columnIndexOfCustomerName)) {
            _tmpCustomerName = null
          } else {
            _tmpCustomerName = _stmt.getText(_columnIndexOfCustomerName)
          }
          val _tmpCustomerPhone: String?
          if (_stmt.isNull(_columnIndexOfCustomerPhone)) {
            _tmpCustomerPhone = null
          } else {
            _tmpCustomerPhone = _stmt.getText(_columnIndexOfCustomerPhone)
          }
          _tmpInvoice =
              Invoice(_tmpId,_tmpTimestamp,_tmpStoreName,_tmpTotalAmount,_tmpProfit,_tmpCustomerName,_tmpCustomerPhone)
          val _tmpItemsCollection: MutableList<InvoiceItem>
          val _tmpKey_1: Long
          _tmpKey_1 = _stmt.getLong(_columnIndexOfId)
          _tmpItemsCollection = checkNotNull(_collectionItems.get(_tmpKey_1))
          _item = InvoiceWithItems(_tmpInvoice,_tmpItemsCollection)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllInvoicesList(): List<Invoice> {
    val _sql: String = "SELECT * FROM invoices"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfStoreName: Int = getColumnIndexOrThrow(_stmt, "storeName")
        val _columnIndexOfTotalAmount: Int = getColumnIndexOrThrow(_stmt, "totalAmount")
        val _columnIndexOfProfit: Int = getColumnIndexOrThrow(_stmt, "profit")
        val _columnIndexOfCustomerName: Int = getColumnIndexOrThrow(_stmt, "customerName")
        val _columnIndexOfCustomerPhone: Int = getColumnIndexOrThrow(_stmt, "customerPhone")
        val _result: MutableList<Invoice> = mutableListOf()
        while (_stmt.step()) {
          val _item: Invoice
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpStoreName: String
          _tmpStoreName = _stmt.getText(_columnIndexOfStoreName)
          val _tmpTotalAmount: Double
          _tmpTotalAmount = _stmt.getDouble(_columnIndexOfTotalAmount)
          val _tmpProfit: Double
          _tmpProfit = _stmt.getDouble(_columnIndexOfProfit)
          val _tmpCustomerName: String?
          if (_stmt.isNull(_columnIndexOfCustomerName)) {
            _tmpCustomerName = null
          } else {
            _tmpCustomerName = _stmt.getText(_columnIndexOfCustomerName)
          }
          val _tmpCustomerPhone: String?
          if (_stmt.isNull(_columnIndexOfCustomerPhone)) {
            _tmpCustomerPhone = null
          } else {
            _tmpCustomerPhone = _stmt.getText(_columnIndexOfCustomerPhone)
          }
          _item =
              Invoice(_tmpId,_tmpTimestamp,_tmpStoreName,_tmpTotalAmount,_tmpProfit,_tmpCustomerName,_tmpCustomerPhone)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllInvoiceItemsList(): List<InvoiceItem> {
    val _sql: String = "SELECT * FROM invoice_items"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfInvoiceId: Int = getColumnIndexOrThrow(_stmt, "invoiceId")
        val _columnIndexOfProductId: Int = getColumnIndexOrThrow(_stmt, "productId")
        val _columnIndexOfProductName: Int = getColumnIndexOrThrow(_stmt, "productName")
        val _columnIndexOfQuantity: Int = getColumnIndexOrThrow(_stmt, "quantity")
        val _columnIndexOfSellPrice: Int = getColumnIndexOrThrow(_stmt, "sellPrice")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _result: MutableList<InvoiceItem> = mutableListOf()
        while (_stmt.step()) {
          val _item: InvoiceItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpInvoiceId: Int
          _tmpInvoiceId = _stmt.getLong(_columnIndexOfInvoiceId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item =
              InvoiceItem(_tmpId,_tmpInvoiceId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpSellPrice,_tmpImportPrice)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getInvoiceItems(invoiceId: Int): Flow<List<InvoiceItem>> {
    val _sql: String = "SELECT * FROM invoice_items WHERE invoiceId = ?"
    return createFlow(__db, false, arrayOf("invoice_items")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, invoiceId.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfInvoiceId: Int = getColumnIndexOrThrow(_stmt, "invoiceId")
        val _columnIndexOfProductId: Int = getColumnIndexOrThrow(_stmt, "productId")
        val _columnIndexOfProductName: Int = getColumnIndexOrThrow(_stmt, "productName")
        val _columnIndexOfQuantity: Int = getColumnIndexOrThrow(_stmt, "quantity")
        val _columnIndexOfSellPrice: Int = getColumnIndexOrThrow(_stmt, "sellPrice")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _result: MutableList<InvoiceItem> = mutableListOf()
        while (_stmt.step()) {
          val _item: InvoiceItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpInvoiceId: Int
          _tmpInvoiceId = _stmt.getLong(_columnIndexOfInvoiceId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item =
              InvoiceItem(_tmpId,_tmpInvoiceId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpSellPrice,_tmpImportPrice)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteInvoiceById(invoiceId: Int) {
    val _sql: String = "DELETE FROM invoices WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, invoiceId.toLong())
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateStoreName(oldName: String, newName: String) {
    val _sql: String =
        "UPDATE invoices SET storeName = ?, customerName = ? WHERE storeName = ? OR customerName = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, newName)
        _argIndex = 2
        _stmt.bindText(_argIndex, newName)
        _argIndex = 3
        _stmt.bindText(_argIndex, oldName)
        _argIndex = 4
        _stmt.bindText(_argIndex, oldName)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteInvoiceItemsByInvoiceId(invoiceId: Int) {
    val _sql: String = "DELETE FROM invoice_items WHERE invoiceId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, invoiceId.toLong())
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAllInvoices() {
    val _sql: String = "DELETE FROM invoices"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAllInvoiceItems() {
    val _sql: String = "DELETE FROM invoice_items"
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
      fun __fetchRelationshipinvoiceItemsAscomExampleDataInvoiceItem(_connection: SQLiteConnection,
      _map: LongSparseArray<MutableList<InvoiceItem>>) {
    if (_map.isEmpty()) {
      return
    }
    if (_map.size() > 999) {
      recursiveFetchLongSparseArray(_map, true) { _tmpMap ->
        __fetchRelationshipinvoiceItemsAscomExampleDataInvoiceItem(_connection, _tmpMap)
      }
      return
    }
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT `id`,`invoiceId`,`productId`,`productName`,`quantity`,`sellPrice`,`importPrice` FROM `invoice_items` WHERE `invoiceId` IN (")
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
      val _itemKeyIndex: Int = getColumnIndex(_stmt, "invoiceId")
      if (_itemKeyIndex == -1) {
        return
      }
      val _columnIndexOfId: Int = 0
      val _columnIndexOfInvoiceId: Int = 1
      val _columnIndexOfProductId: Int = 2
      val _columnIndexOfProductName: Int = 3
      val _columnIndexOfQuantity: Int = 4
      val _columnIndexOfSellPrice: Int = 5
      val _columnIndexOfImportPrice: Int = 6
      while (_stmt.step()) {
        val _tmpKey: Long
        _tmpKey = _stmt.getLong(_itemKeyIndex)
        val _tmpRelation: MutableList<InvoiceItem>? = _map.get(_tmpKey)
        if (_tmpRelation != null) {
          val _item_1: InvoiceItem
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpInvoiceId: Int
          _tmpInvoiceId = _stmt.getLong(_columnIndexOfInvoiceId).toInt()
          val _tmpProductId: Int
          _tmpProductId = _stmt.getLong(_columnIndexOfProductId).toInt()
          val _tmpProductName: String
          _tmpProductName = _stmt.getText(_columnIndexOfProductName)
          val _tmpQuantity: Int
          _tmpQuantity = _stmt.getLong(_columnIndexOfQuantity).toInt()
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          _item_1 =
              InvoiceItem(_tmpId,_tmpInvoiceId,_tmpProductId,_tmpProductName,_tmpQuantity,_tmpSellPrice,_tmpImportPrice)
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
