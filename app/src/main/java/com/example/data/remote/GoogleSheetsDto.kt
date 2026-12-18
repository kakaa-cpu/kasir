package com.example.data.remote

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SpreadsheetMetadataResponse(
  val properties: SpreadsheetProperties? = null,
  val sheets: List<SheetEntry> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SpreadsheetProperties(
  val title: String? = null,
)

@JsonClass(generateAdapter = true)
data class SheetEntry(
  val properties: SheetProperties? = null,
)

@JsonClass(generateAdapter = true)
data class SheetProperties(
  val sheetId: Int? = null,
  val title: String? = null,
)

@JsonClass(generateAdapter = true)
data class BatchUpdateSpreadsheetRequest(
  val requests: List<BatchUpdateRequestItem>,
)

@JsonClass(generateAdapter = true)
data class BatchUpdateRequestItem(
  val addSheet: AddSheetRequest? = null,
)

@JsonClass(generateAdapter = true)
data class AddSheetRequest(
  val properties: AddSheetProperties,
)

@JsonClass(generateAdapter = true)
data class AddSheetProperties(
  val title: String,
)

@JsonClass(generateAdapter = true)
data class ValueRangeDto(
  val range: String? = null,
  val majorDimension: String = "ROWS",
  val values: List<List<String>>? = null,
)

@JsonClass(generateAdapter = true)
data class ClearValuesRequest(
  val unused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class UserInfoDto(
  val email: String? = null,
  val name: String? = null,
)
