package com.example.`data`

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _productDao: Lazy<ProductDao> = lazy {
    ProductDao_Impl(this)
  }

  private val _categoryDao: Lazy<CategoryDao> = lazy {
    CategoryDao_Impl(this)
  }

  private val _invoiceDao: Lazy<InvoiceDao> = lazy {
    InvoiceDao_Impl(this)
  }

  private val _importOrderDao: Lazy<ImportOrderDao> = lazy {
    ImportOrderDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(6,
        "98698c3016f0702b680c91bb85705ea4", "fb151f096688a82f5f1fed34520e60c0") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `products` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `categoryId` INTEGER, `importPrice` REAL NOT NULL, `sellPrice` REAL NOT NULL, `trackInventory` INTEGER NOT NULL, `stockQuantity` INTEGER NOT NULL, `imageUri` TEXT, `supplierName` TEXT NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `invoices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestamp` INTEGER NOT NULL, `storeName` TEXT NOT NULL, `totalAmount` REAL NOT NULL, `profit` REAL NOT NULL, `customerName` TEXT, `customerPhone` TEXT)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `invoice_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `invoiceId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `sellPrice` REAL NOT NULL, `importPrice` REAL NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `import_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestamp` INTEGER NOT NULL, `supplierName` TEXT NOT NULL, `totalAmount` REAL NOT NULL, `isDraft` INTEGER NOT NULL, `invoiceImageUri` TEXT)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `import_order_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `importOrderId` INTEGER NOT NULL, `productId` INTEGER NOT NULL, `productName` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `importPrice` REAL NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '98698c3016f0702b680c91bb85705ea4')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `categories`")
        connection.execSQL("DROP TABLE IF EXISTS `products`")
        connection.execSQL("DROP TABLE IF EXISTS `invoices`")
        connection.execSQL("DROP TABLE IF EXISTS `invoice_items`")
        connection.execSQL("DROP TABLE IF EXISTS `import_orders`")
        connection.execSQL("DROP TABLE IF EXISTS `import_order_items`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection):
          RoomOpenDelegate.ValidationResult {
        val _columnsCategories: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsCategories.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsCategories.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysCategories: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesCategories: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoCategories: TableInfo = TableInfo("categories", _columnsCategories,
            _foreignKeysCategories, _indicesCategories)
        val _existingCategories: TableInfo = read(connection, "categories")
        if (!_infoCategories.equals(_existingCategories)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |categories(com.example.data.Category).
              | Expected:
              |""".trimMargin() + _infoCategories + """
              |
              | Found:
              |""".trimMargin() + _existingCategories)
        }
        val _columnsProducts: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsProducts.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("categoryId", TableInfo.Column("categoryId", "INTEGER", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("importPrice", TableInfo.Column("importPrice", "REAL", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("sellPrice", TableInfo.Column("sellPrice", "REAL", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("trackInventory", TableInfo.Column("trackInventory", "INTEGER", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("stockQuantity", TableInfo.Column("stockQuantity", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("imageUri", TableInfo.Column("imageUri", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsProducts.put("supplierName", TableInfo.Column("supplierName", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysProducts: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesProducts: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoProducts: TableInfo = TableInfo("products", _columnsProducts, _foreignKeysProducts,
            _indicesProducts)
        val _existingProducts: TableInfo = read(connection, "products")
        if (!_infoProducts.equals(_existingProducts)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |products(com.example.data.Product).
              | Expected:
              |""".trimMargin() + _infoProducts + """
              |
              | Found:
              |""".trimMargin() + _existingProducts)
        }
        val _columnsInvoices: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsInvoices.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("storeName", TableInfo.Column("storeName", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("totalAmount", TableInfo.Column("totalAmount", "REAL", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("profit", TableInfo.Column("profit", "REAL", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("customerName", TableInfo.Column("customerName", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoices.put("customerPhone", TableInfo.Column("customerPhone", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysInvoices: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesInvoices: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoInvoices: TableInfo = TableInfo("invoices", _columnsInvoices, _foreignKeysInvoices,
            _indicesInvoices)
        val _existingInvoices: TableInfo = read(connection, "invoices")
        if (!_infoInvoices.equals(_existingInvoices)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |invoices(com.example.data.Invoice).
              | Expected:
              |""".trimMargin() + _infoInvoices + """
              |
              | Found:
              |""".trimMargin() + _existingInvoices)
        }
        val _columnsInvoiceItems: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsInvoiceItems.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("invoiceId", TableInfo.Column("invoiceId", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("productId", TableInfo.Column("productId", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("productName", TableInfo.Column("productName", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("quantity", TableInfo.Column("quantity", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("sellPrice", TableInfo.Column("sellPrice", "REAL", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsInvoiceItems.put("importPrice", TableInfo.Column("importPrice", "REAL", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysInvoiceItems: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesInvoiceItems: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoInvoiceItems: TableInfo = TableInfo("invoice_items", _columnsInvoiceItems,
            _foreignKeysInvoiceItems, _indicesInvoiceItems)
        val _existingInvoiceItems: TableInfo = read(connection, "invoice_items")
        if (!_infoInvoiceItems.equals(_existingInvoiceItems)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |invoice_items(com.example.data.InvoiceItem).
              | Expected:
              |""".trimMargin() + _infoInvoiceItems + """
              |
              | Found:
              |""".trimMargin() + _existingInvoiceItems)
        }
        val _columnsImportOrders: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsImportOrders.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrders.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrders.put("supplierName", TableInfo.Column("supplierName", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrders.put("totalAmount", TableInfo.Column("totalAmount", "REAL", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrders.put("isDraft", TableInfo.Column("isDraft", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrders.put("invoiceImageUri", TableInfo.Column("invoiceImageUri", "TEXT",
            false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysImportOrders: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesImportOrders: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoImportOrders: TableInfo = TableInfo("import_orders", _columnsImportOrders,
            _foreignKeysImportOrders, _indicesImportOrders)
        val _existingImportOrders: TableInfo = read(connection, "import_orders")
        if (!_infoImportOrders.equals(_existingImportOrders)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |import_orders(com.example.data.ImportOrder).
              | Expected:
              |""".trimMargin() + _infoImportOrders + """
              |
              | Found:
              |""".trimMargin() + _existingImportOrders)
        }
        val _columnsImportOrderItems: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsImportOrderItems.put("id", TableInfo.Column("id", "INTEGER", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrderItems.put("importOrderId", TableInfo.Column("importOrderId", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrderItems.put("productId", TableInfo.Column("productId", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrderItems.put("productName", TableInfo.Column("productName", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrderItems.put("quantity", TableInfo.Column("quantity", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsImportOrderItems.put("importPrice", TableInfo.Column("importPrice", "REAL", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysImportOrderItems: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesImportOrderItems: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoImportOrderItems: TableInfo = TableInfo("import_order_items",
            _columnsImportOrderItems, _foreignKeysImportOrderItems, _indicesImportOrderItems)
        val _existingImportOrderItems: TableInfo = read(connection, "import_order_items")
        if (!_infoImportOrderItems.equals(_existingImportOrderItems)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |import_order_items(com.example.data.ImportOrderItem).
              | Expected:
              |""".trimMargin() + _infoImportOrderItems + """
              |
              | Found:
              |""".trimMargin() + _existingImportOrderItems)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "categories", "products",
        "invoices", "invoice_items", "import_orders", "import_order_items")
  }

  public override fun clearAllTables() {
    super.performClear(false, "categories", "products", "invoices", "invoice_items",
        "import_orders", "import_order_items")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(ProductDao::class, ProductDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(CategoryDao::class, CategoryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(InvoiceDao::class, InvoiceDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(ImportOrderDao::class, ImportOrderDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override
      fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>):
      List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun productDao(): ProductDao = _productDao.value

  public override fun categoryDao(): CategoryDao = _categoryDao.value

  public override fun invoiceDao(): InvoiceDao = _invoiceDao.value

  public override fun importOrderDao(): ImportOrderDao = _importOrderDao.value
}
