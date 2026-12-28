package np.kharcha

/** Synthetic notification previews. No device captures or provider account data. */
internal object WalletFixture {
    const val BANK = "NIC ASIA BANK LTD."

    fun receipt(sender: String) =
        "Dear Demo,\nYou have received NPR. 125.5 from $sender in your eSewa account.\nThank you.\neSewa."

    const val TRANSFER = "Dear Demo,\nYou have transferred NPR. 46.0 to Test Recipient.\nThank you.\neSewa."

    fun purchase(merchant: String) =
        "Dear Demo,\nYour transaction of Rs. 83.0 for $merchant has been successfully completed.\nThank you.\neSewa."
}
