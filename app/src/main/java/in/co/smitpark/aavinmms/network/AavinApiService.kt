package `in`.co.smitpark.aavinmms.network

import `in`.co.smitpark.aavinmms.model.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface AavinApiService {

    @POST("api/mobile/login")
    suspend fun login(@Body body: LoginRequest): Response<LoginResponse>

    @GET("api/mobile/members")
    suspend fun getMembers(
        @Query("q") query: String = "",
        @Query("kyc_status") kycStatus: String = "",
        @Query("animal_type") animalType: String = "",
        @Query("gender") gender: String = ""
    ): Response<MembersResponse>

    @Multipart
    @POST("api/mobile/members/save")
    suspend fun saveMember(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photo: MultipartBody.Part? = null,
        @Part aadharDoc: MultipartBody.Part? = null,
        @Part panDoc: MultipartBody.Part? = null,
        @Part rationDoc: MultipartBody.Part? = null,
        @Part passbookDoc: MultipartBody.Part? = null
    ): Response<BasicResponse>

    @POST("api/mobile/members/delete")
    suspend fun deleteMember(@Body body: DeleteRequest): Response<BasicResponse>

    @POST("api/mobile/open-lookup")
    suspend fun openLookup(@Body body: OpenLookupRequest): Response<OpenLookupResponse>

    @GET("api/mobile/reports-urls")
    suspend fun getReportUrls(): Response<ReportUrlsResponse>

    @Multipart
    @POST("api/mobile/import")
    suspend fun importMembers(
        @Part importFile: MultipartBody.Part,
        @Part("update_existing") updateExisting: RequestBody
    ): Response<BasicResponse>

    @Multipart
    @POST("api/mobile/open-save")
    suspend fun openSave(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part photo: MultipartBody.Part? = null,
        @Part aadharDoc: MultipartBody.Part? = null,
        @Part panDoc: MultipartBody.Part? = null,
        @Part rationDoc: MultipartBody.Part? = null,
        @Part passbookDoc: MultipartBody.Part? = null
    ): Response<BasicResponse>
}
