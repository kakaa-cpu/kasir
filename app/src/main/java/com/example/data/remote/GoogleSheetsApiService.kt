package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface GoogleSheetsApiService {

  @GET("v4/spreadsheets/{spreadsheetId}")
  suspend fun getSpreadsheetMetadata(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Query("fields") fields: String = "properties.title,sheets.properties",
  ): SpreadsheetMetadataResponse

  @POST("v4/spreadsheets/{spreadsheetId}:batchUpdate")
  suspend fun batchUpdateSpreadsheet(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Body body: BatchUpdateSpreadsheetRequest,
  )

  @GET("v4/spreadsheets/{spreadsheetId}/values/{range}")
  suspend fun getValues(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Path("range", encoded = true) range: String,
    @Query("valueRenderOption") valueRenderOption: String = "FORMATTED_VALUE",
  ): ValueRangeDto

  @PUT("v4/spreadsheets/{spreadsheetId}/values/{range}")
  suspend fun updateValues(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Path("range", encoded = true) range: String,
    @Query("valueInputOption") valueInputOption: String = "USER_ENTERED",
    @Body body: ValueRangeDto,
  )

  @POST("v4/spreadsheets/{spreadsheetId}/values/{range}:append")
  suspend fun appendValues(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Path("range", encoded = true) range: String,
    @Query("valueInputOption") valueInputOption: String = "USER_ENTERED",
    @Query("insertDataOption") insertDataOption: String = "INSERT_ROWS",
    @Body body: ValueRangeDto,
  )

  @POST("v4/spreadsheets/{spreadsheetId}/values/{range}:clear")
  suspend fun clearValues(
    @Header("Authorization") bearerToken: String,
    @Path("spreadsheetId") spreadsheetId: String,
    @Path("range", encoded = true) range: String,
    @Body body: ClearValuesRequest = ClearValuesRequest(),
  )

  @GET
  suspend fun getUserInfo(
    @Url url: String = "https://www.googleapis.com/oauth2/v3/userinfo",
    @Header("Authorization") bearerToken: String,
  ): UserInfoDto

  companion object {
    private const val BASE_URL = "https://sheets.googleapis.com/"

    fun create(moshi: com.squareup.moshi.Moshi): GoogleSheetsApiService {
      val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
      }
      val client =
        OkHttpClient.Builder()
          .connectTimeout(20, TimeUnit.SECONDS)
          .readTimeout(25, TimeUnit.SECONDS)
          .writeTimeout(25, TimeUnit.SECONDS)
          .addInterceptor(logging)
          .build()

      return Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GoogleSheetsApiService::class.java)
    }
  }
}
