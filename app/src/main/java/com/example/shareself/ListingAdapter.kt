package com.example.shareself

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.example.shareself.databinding.ItemListingBinding

// RecyclerView adapter for displaying marketplace items in a list or grid
class ListingAdapter(
    private val onClick: (ListingItem) -> Unit
) : RecyclerView.Adapter<ListingAdapter.ListingViewHolder>() {

    private val items = mutableListOf<ListingItem>()

    // Updates the adapter data and refreshes the RecyclerView
    fun submitList(newItems: List<ListingItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    // Inflates the item layout for each listing card
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ListingViewHolder {
        val binding = ItemListingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ListingViewHolder(binding)
    }

    // Binds listing data to the ViewHolder at the given position
    override fun onBindViewHolder(holder: ListingViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    // ViewHolder class that holds views for individual listing cards
    inner class ListingViewHolder(
        private val binding: ItemListingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        // Populates views with item details and sets image with fallback placeholder
        fun bind(item: ListingItem) {
            binding.tvBadge.text = item.listingType
            binding.tvStatus.text = item.status
            binding.tvTitle.text = item.title
            binding.tvOwner.text = "By ${item.ownerName} • ${item.category}"
            binding.tvPrice.text = when (item.listingType) {
                "GIVEAWAY" -> "Free"
                "LEND" -> "Borrow / Lend"
                "RENT" -> "₹${item.price.toInt()} (Rent)"
                else -> "₹${item.price.toInt()}"
            }

            // Decode Base64 string to Bitmap if available, otherwise show placeholder icon
            val bmp = ShareShelfUtils.decodeBase64ToBitmap(item.imageBase64)
            if (bmp != null) {
                binding.ivItemThumb.setImageBitmap(bmp)
                binding.ivItemThumb.scaleType = ImageView.ScaleType.CENTER_CROP
                binding.ivItemThumb.setPadding(0, 0, 0, 0)
            } else {
                binding.ivItemThumb.setImageResource(R.drawable.ic_image)
                binding.ivItemThumb.scaleType = ImageView.ScaleType.CENTER_INSIDE
                val p = (14 * binding.root.context.resources.displayMetrics.density).toInt()
                binding.ivItemThumb.setPadding(p, p, p, p)
            }

            // Click listener to open listing details
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}
