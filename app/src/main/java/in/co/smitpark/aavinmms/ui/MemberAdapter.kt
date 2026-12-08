package `in`.co.smitpark.aavinmms.ui

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import `in`.co.smitpark.aavinmms.R
import `in`.co.smitpark.aavinmms.databinding.ItemMemberBinding
import `in`.co.smitpark.aavinmms.model.Member
import `in`.co.smitpark.aavinmms.network.GlideAuth

class MemberAdapter(
    private val onClick: (Member) -> Unit
) : RecyclerView.Adapter<MemberAdapter.VH>() {

    private var items: List<Member> = emptyList()

    fun submitList(list: List<Member>) {
        items = list
        notifyDataSetChanged()
    }

    inner class VH(val b: ItemMemberBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemMemberBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val m = items[position]
        val ctx = holder.b.root.context

        holder.b.tvMemCode.text = "#${m.memCode}"
        holder.b.tvName.text = m.name
        holder.b.tvSubtitle.text = "${m.fatherName.ifBlank { "-" }} • ${m.animalType} • ${m.mobileNo.ifBlank { "No Mobile" }}"
        holder.b.tvBank.text = if (m.bankName.isNotBlank() || m.accNo.isNotBlank()) {
            "Bank: ${m.bankName} ${m.accNo}"
        } else {
            "Bank details pending"
        }

        // Load authenticated member thumbnail via Glide
        if (m.photoHas && m.photoUrl.isNotBlank()) {
            Glide.with(ctx)
                .load(GlideAuth.buildGlideUrl(ctx, m.photoUrl))
                .transform(CenterCrop(), RoundedCorners(16))
                .placeholder(R.mipmap.ic_launcher)
                .error(R.mipmap.ic_launcher)
                .into(holder.b.ivAvatar)
        } else {
            Glide.with(ctx).clear(holder.b.ivAvatar)
            holder.b.ivAvatar.setImageResource(R.mipmap.ic_launcher)
        }

        if (m.kycComplete) {
            holder.b.tvKycBadge.text = "KYC OK"
            holder.b.tvKycBadge.setBackgroundColor(Color.parseColor("#DCFCE7"))
            holder.b.tvKycBadge.setTextColor(Color.parseColor("#166534"))
        } else {
            holder.b.tvKycBadge.text = "PENDING"
            holder.b.tvKycBadge.setBackgroundColor(Color.parseColor("#FEF3C7"))
            holder.b.tvKycBadge.setTextColor(Color.parseColor("#92400E"))
        }

        holder.b.root.setOnClickListener { onClick(m) }
    }
}
