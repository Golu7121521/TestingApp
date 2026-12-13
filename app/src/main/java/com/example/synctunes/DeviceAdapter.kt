package com.example.synctunes

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class DeviceAdapter(private val onClick: (FoundDevice) -> Unit) :
    RecyclerView.Adapter<DeviceAdapter.VH>() {

    private val items = mutableListOf<FoundDevice>()

    var connectedAddress: String? = null
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    fun submit(list: List<FoundDevice>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.deviceName)
        val address: TextView = view.findViewById(R.id.deviceAddress)
        val badge: TextView = view.findViewById(R.id.deviceBadge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_device, parent, false))

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val device = items[position]
        holder.name.text = device.name
        holder.address.text = if (device.isSelf) "${device.address}  (this phone)" else device.address
        holder.badge.visibility = if (device.address == connectedAddress) View.VISIBLE else View.GONE
        holder.itemView.setOnClickListener { onClick(device) }
    }
}
