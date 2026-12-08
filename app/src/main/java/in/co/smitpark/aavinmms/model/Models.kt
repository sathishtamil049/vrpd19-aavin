package `in`.co.smitpark.aavinmms.model

import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class LoginRequest(
    val username: String,
    val password: String
)

data class LoginResponse(
    val ok: Boolean = false,
    val token: String? = null,
    @SerializedName("expires_in") val expiresIn: Long = 3600,
    val user: UserInfo? = null,
    val error: String? = null
)

data class UserInfo(
    val id: Int = 0,
    val username: String = "",
    @SerializedName("full_name") val fullName: String = "",
    val role: String = "operator"
)

data class StatsInfo(
    val total: Int = 0,
    @SerializedName("cow_cnt") val cowCnt: Int = 0,
    @SerializedName("buffalo_cnt") val buffaloCnt: Int = 0,
    @SerializedName("both_cnt") val bothCnt: Int = 0,
    @SerializedName("kyc_complete") val kycComplete: Int = 0,
    @SerializedName("kyc_pending") val kycPending: Int = 0
)

data class MembersResponse(
    val ok: Boolean = false,
    val members: List<Member> = emptyList(),
    val stats: StatsInfo? = null,
    @SerializedName("session_expired") val sessionExpired: Boolean = false,
    val error: String? = null
)

data class Member(
    @SerializedName("enc_id") val encId: String = "",
    @SerializedName("mem_code") val memCode: String = "",
    @SerializedName("reg_date") val regDate: String = "",
    @SerializedName("animal_type") val animalType: String = "Cow",
    val gender: String = "Male",
    val name: String = "",
    @SerializedName("father_name") val fatherName: String = "",
    @SerializedName("pan_card_no") val panCardNo: String = "",
    @SerializedName("ration_card_no") val rationCardNo: String = "",
    @SerializedName("aadhar_no") val aadharNo: String = "",
    @SerializedName("mobile_no") val mobileNo: String = "",
    @SerializedName("bank_name") val bankName: String = "",
    @SerializedName("acc_no") val accNo: String = "",
    val ifsc: String = "",
    @SerializedName("branch_name") val branchName: String = "",
    @SerializedName("photo_has") val photoHas: Boolean = false,
    @SerializedName("aadhar_doc_has") val aadharDocHas: Boolean = false,
    @SerializedName("pan_doc_has") val panDocHas: Boolean = false,
    @SerializedName("ration_doc_has") val rationDocHas: Boolean = false,
    @SerializedName("passbook_doc_has") val passbookDocHas: Boolean = false,
    @SerializedName("photo_url") val photoUrl: String = "",
    @SerializedName("aadhar_doc_url") val aadharDocUrl: String = "",
    @SerializedName("aadhar_doc_type") val aadharDocType: String = "",
    @SerializedName("pan_doc_url") val panDocUrl: String = "",
    @SerializedName("pan_doc_type") val panDocType: String = "",
    @SerializedName("ration_doc_url") val rationDocUrl: String = "",
    @SerializedName("ration_doc_type") val rationDocType: String = "",
    @SerializedName("passbook_doc_url") val passbookDocUrl: String = "",
    @SerializedName("passbook_doc_type") val passbookDocType: String = "",
    @SerializedName("pdf_url") val pdfUrl: String = "",
    @SerializedName("kyc_complete") val kycComplete: Boolean = false
) : Serializable

data class BasicResponse(
    val ok: Boolean = false,
    @SerializedName("enc_id") val encId: String? = null,
    val message: String? = null,
    val error: String? = null,
    @SerializedName("session_expired") val sessionExpired: Boolean = false
)

data class DeleteRequest(
    @SerializedName("enc_id") val encId: String
)

data class OpenLookupRequest(
    @SerializedName("mem_code") val memCode: String
)

data class OpenLookupResponse(
    val ok: Boolean = false,
    @SerializedName("not_found") val notFound: Boolean = false,
    @SerializedName("mem_code") val memCode: String? = null,
    val member: Member? = null,
    val error: String? = null
)


data class ReportUrlsResponse(
    val ok: Boolean = false,
    @SerializedName("all_pdf_url") val allPdfUrl: String = "",
    @SerializedName("kyc_checklist_url") val kycChecklistUrl: String = "",
    @SerializedName("kyc_pending_url") val kycPendingUrl: String = "",
    @SerializedName("tamil_notice_url") val tamilNoticeUrl: String = "",
    @SerializedName("export_csv_url") val exportCsvUrl: String = "",
    val error: String? = null
)
