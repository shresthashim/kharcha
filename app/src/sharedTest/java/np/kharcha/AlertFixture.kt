package np.kharcha

import java.time.LocalDateTime

internal object AlertFixture {
    const val APP = "example.messages"
    const val SENDER = "NICA_ALERT"
    const val BODY = "Your 000###00000 has been Credited by NPR 125.50 on 10/01/2025 09:10:11, " +
        "Remarks: DEMO.01 SAMPLE01 TEST000.\nNIC ASIA BANK"
    val time = LocalDateTime.of(2025, 1, 10, 9, 10, 11).atZone(kathmandu).toInstant().toEpochMilli()
    val credit = Detection(Source.BANK, time, 12550L, Kind.INCOME, State.CONFIRMED)
    val debitBody = BODY.replace("Credited", "Debited")
    val debit = credit.copy(kind = Kind.PAYMENT)
}
