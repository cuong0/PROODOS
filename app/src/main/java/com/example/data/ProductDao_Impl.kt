package com.example.`data`

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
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
import kotlinx.coroutines.flow.Flow

@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class ProductDao_Impl(
  __db: RoomDatabase,
) : ProductDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfProduct: EntityInsertAdapter<Product>

  private val __deleteAdapterOfProduct: EntityDeleteOrUpdateAdapter<Product>

  private val __updateAdapterOfProduct: EntityDeleteOrUpdateAdapter<Product>
  init {
    this.__db = __db
    this.__insertAdapterOfProduct = object : EntityInsertAdapter<Product>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `products` (`id`,`name`,`categoryId`,`importPrice`,`sellPrice`,`trackInventory`,`stockQuantity`,`imageUri`,`supplierName`) VALUES (nullif(?, 0),?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: Product) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindText(2, entity.name)
        val _tmpCategoryId: Int? = entity.categoryId
        if (_tmpCategoryId == null) {
          statement.bindNull(3)
        } else {
          statement.bindLong(3, _tmpCategoryId.toLong())
        }
        statement.bindDouble(4, entity.importPrice)
        statement.bindDouble(5, entity.sellPrice)
        val _tmp: Int = if (entity.trackInventory) 1 else 0
        statement.bindLong(6, _tmp.toLong())
        statement.bindLong(7, entity.stockQuantity.toLong())
        val _tmpImageUri: String? = entity.imageUri
        if (_tmpImageUri == null) {
          statement.bindNull(8)
        } else {
          statement.bindText(8, _tmpImageUri)
        }
        statement.bindText(9, entity.supplierName)
      }
    }
    this.__deleteAdapterOfProduct = object : EntityDeleteOrUpdateAdapter<Product>() {
      protected override fun createQuery(): String = "DELETE FROM `products` WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Product) {
        statement.bindLong(1, entity.id.toLong())
      }
    }
    this.__updateAdapterOfProduct = object : EntityDeleteOrUpdateAdapter<Product>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `products` SET `id` = ?,`name` = ?,`categoryId` = ?,`importPrice` = ?,`sellPrice` = ?,`trackInventory` = ?,`stockQuantity` = ?,`imageUri` = ?,`supplierName` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: Product) {
        statement.bindLong(1, entity.id.toLong())
        statement.bindText(2, entity.name)
        val _tmpCategoryId: Int? = entity.categoryId
        if (_tmpCategoryId == null) {
          statement.bindNull(3)
        } else {
          statement.bindLong(3, _tmpCategoryId.toLong())
        }
        statement.bindDouble(4, entity.importPrice)
        statement.bindDouble(5, entity.sellPrice)
        val _tmp: Int = if (entity.trackInventory) 1 else 0
        statement.bindLong(6, _tmp.toLong())
        statement.bindLong(7, entity.stockQuantity.toLong())
        val _tmpImageUri: String? = entity.imageUri
        if (_tmpImageUri == null) {
          statement.bindNull(8)
        } else {
          statement.bindText(8, _tmpImageUri)
        }
        statement.bindText(9, entity.supplierName)
        statement.bindLong(10, entity.id.toLong())
      }
    }
  }

  public override suspend fun insertProduct(product: Product): Long = performSuspending(__db, false,
      true) { _connection ->
    val _result: Long = __insertAdapterOfProduct.insertAndReturnId(_connection, product)
    _result
  }

  public override suspend fun insertProducts(products: List<Product>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfProduct.insert(_connection, products)
  }

  public override suspend fun deleteProduct(product: Product): Unit = performSuspending(__db, false,
      true) { _connection ->
    __deleteAdapterOfProduct.handle(_connection, product)
  }

  public override suspend fun updateProduct(product: Product): Unit = performSuspending(__db, false,
      true) { _connection ->
    __updateAdapterOfProduct.handle(_connection, product)
  }

  public override fun getAllProducts(): Flow<List<Product>> {
    val _sql: String = "SELECT * FROM products ORDER BY name ASC"
    return createFlow(__db, false, arrayOf("products")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCategoryId: Int = getColumnIndexOrThrow(_stmt, "categoryId")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _columnIndexOfSellPrice: Int = getColumnIndexOrThrow(_stmt, "sellPrice")
        val _columnIndexOfTrackInventory: Int = getColumnIndexOrThrow(_stmt, "trackInventory")
        val _columnIndexOfStockQuantity: Int = getColumnIndexOrThrow(_stmt, "stockQuantity")
        val _columnIndexOfImageUri: Int = getColumnIndexOrThrow(_stmt, "imageUri")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _result: MutableList<Product> = mutableListOf()
        while (_stmt.step()) {
          val _item: Product
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCategoryId: Int?
          if (_stmt.isNull(_columnIndexOfCategoryId)) {
            _tmpCategoryId = null
          } else {
            _tmpCategoryId = _stmt.getLong(_columnIndexOfCategoryId).toInt()
          }
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpTrackInventory: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfTrackInventory).toInt()
          _tmpTrackInventory = _tmp != 0
          val _tmpStockQuantity: Int
          _tmpStockQuantity = _stmt.getLong(_columnIndexOfStockQuantity).toInt()
          val _tmpImageUri: String?
          if (_stmt.isNull(_columnIndexOfImageUri)) {
            _tmpImageUri = null
          } else {
            _tmpImageUri = _stmt.getText(_columnIndexOfImageUri)
          }
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          _item =
              Product(_tmpId,_tmpName,_tmpCategoryId,_tmpImportPrice,_tmpSellPrice,_tmpTrackInventory,_tmpStockQuantity,_tmpImageUri,_tmpSupplierName)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getProductById(id: Int): Product? {
    val _sql: String = "SELECT * FROM products WHERE id = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, id.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCategoryId: Int = getColumnIndexOrThrow(_stmt, "categoryId")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _columnIndexOfSellPrice: Int = getColumnIndexOrThrow(_stmt, "sellPrice")
        val _columnIndexOfTrackInventory: Int = getColumnIndexOrThrow(_stmt, "trackInventory")
        val _columnIndexOfStockQuantity: Int = getColumnIndexOrThrow(_stmt, "stockQuantity")
        val _columnIndexOfImageUri: Int = getColumnIndexOrThrow(_stmt, "imageUri")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _result: Product?
        if (_stmt.step()) {
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCategoryId: Int?
          if (_stmt.isNull(_columnIndexOfCategoryId)) {
            _tmpCategoryId = null
          } else {
            _tmpCategoryId = _stmt.getLong(_columnIndexOfCategoryId).toInt()
          }
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpTrackInventory: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfTrackInventory).toInt()
          _tmpTrackInventory = _tmp != 0
          val _tmpStockQuantity: Int
          _tmpStockQuantity = _stmt.getLong(_columnIndexOfStockQuantity).toInt()
          val _tmpImageUri: String?
          if (_stmt.isNull(_columnIndexOfImageUri)) {
            _tmpImageUri = null
          } else {
            _tmpImageUri = _stmt.getText(_columnIndexOfImageUri)
          }
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          _result =
              Product(_tmpId,_tmpName,_tmpCategoryId,_tmpImportPrice,_tmpSellPrice,_tmpTrackInventory,_tmpStockQuantity,_tmpImageUri,_tmpSupplierName)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllProductsList(): List<Product> {
    val _sql: String = "SELECT * FROM products"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfCategoryId: Int = getColumnIndexOrThrow(_stmt, "categoryId")
        val _columnIndexOfImportPrice: Int = getColumnIndexOrThrow(_stmt, "importPrice")
        val _columnIndexOfSellPrice: Int = getColumnIndexOrThrow(_stmt, "sellPrice")
        val _columnIndexOfTrackInventory: Int = getColumnIndexOrThrow(_stmt, "trackInventory")
        val _columnIndexOfStockQuantity: Int = getColumnIndexOrThrow(_stmt, "stockQuantity")
        val _columnIndexOfImageUri: Int = getColumnIndexOrThrow(_stmt, "imageUri")
        val _columnIndexOfSupplierName: Int = getColumnIndexOrThrow(_stmt, "supplierName")
        val _result: MutableList<Product> = mutableListOf()
        while (_stmt.step()) {
          val _item: Product
          val _tmpId: Int
          _tmpId = _stmt.getLong(_columnIndexOfId).toInt()
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpCategoryId: Int?
          if (_stmt.isNull(_columnIndexOfCategoryId)) {
            _tmpCategoryId = null
          } else {
            _tmpCategoryId = _stmt.getLong(_columnIndexOfCategoryId).toInt()
          }
          val _tmpImportPrice: Double
          _tmpImportPrice = _stmt.getDouble(_columnIndexOfImportPrice)
          val _tmpSellPrice: Double
          _tmpSellPrice = _stmt.getDouble(_columnIndexOfSellPrice)
          val _tmpTrackInventory: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfTrackInventory).toInt()
          _tmpTrackInventory = _tmp != 0
          val _tmpStockQuantity: Int
          _tmpStockQuantity = _stmt.getLong(_columnIndexOfStockQuantity).toInt()
          val _tmpImageUri: String?
          if (_stmt.isNull(_columnIndexOfImageUri)) {
            _tmpImageUri = null
          } else {
            _tmpImageUri = _stmt.getText(_columnIndexOfImageUri)
          }
          val _tmpSupplierName: String
          _tmpSupplierName = _stmt.getText(_columnIndexOfSupplierName)
          _item =
              Product(_tmpId,_tmpName,_tmpCategoryId,_tmpImportPrice,_tmpSellPrice,_tmpTrackInventory,_tmpStockQuantity,_tmpImageUri,_tmpSupplierName)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAllProducts() {
    val _sql: String = "DELETE FROM products"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
