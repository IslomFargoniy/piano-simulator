import LegalPage, { Mail } from '@/components/piano/legal-page';
import TextLink from '@/components/text-link';
import { deleteAccount } from '@/routes';

type PrivacyProps = {
    contactEmail: string | null;
    updatedAt: string;
};

export default function Privacy({ contactEmail, updatedAt }: PrivacyProps) {
    const mail = <Mail address={contactEmail} />;
    const deletePage = (
        <TextLink href={deleteAccount()}>
            piano.simulator.uz/delete-account
        </TextLink>
    );

    return (
        <LegalPage
            title="Maxfiylik siyosati"
            intro={
                <>
                    <p>Oxirgi yangilanish: {updatedAt}</p>
                    <p>
                        Bu siyosat Piano Simulator sayti (piano.simulator.uz) va
                        Android va iOS ilovalari (uz.simulator.piano) qanday
                        ma’lumot olishini, nima uchun ishlatishini va uni qanday
                        o‘chirish mumkinligini tushuntiradi.
                    </p>
                </>
            }
            sections={[
                {
                    title: 'Qisqacha',
                    body: (
                        <ul>
                            <li>
                                Pianino chalish va qo‘shiqlarni o‘rganish
                                ro‘yxatdan o‘tmasdan ishlaydi — bunda serverda
                                siz haqingizda hech narsa saqlanmaydi.
                            </li>
                            <li>
                                Kirsangiz, faqat ismingiz, email manzilingiz va
                                qo‘shiqlardagi natijalaringiz saqlanadi.
                            </li>
                            <li>
                                Reklama, kuzatuv (analytics) xizmatlari yo‘q.
                                Ma’lumotlaringiz sotilmaydi va boshqalarga
                                berilmaydi.
                            </li>
                            <li>
                                Hisobingizni va barcha ma’lumotlaringizni
                                istalgan vaqtda o‘chirishingiz mumkin.
                            </li>
                        </ul>
                    ),
                },
                {
                    title: 'Kirsangiz nima saqlanadi',
                    body: (
                        <ul>
                            <li>
                                <b>Ism va email manzil</b> — hisobingizni tanish
                                va natijalaringizni ko‘rsatish uchun.
                            </li>
                            <li>
                                <b>Google yoki Apple hisobi identifikatori</b> —
                                “Google bilan kirish” yoki “Apple bilan
                                kirish”dan foydalansangiz. Ulardan faqat ism,
                                email va shu identifikator olinadi; kontaktlar,
                                fayllar yoki boshqa ma’lumotlarga ruxsat
                                so‘ralmaydi. Apple’da emailingizni yashirsangiz,
                                Apple bergan yashirin manzil saqlanadi.
                            </li>
                            <li>
                                <b>Parol</b> — saytda email va parol bilan
                                ro‘yxatdan o‘tsangiz. Parol faqat xeshlangan
                                (ochiq bo‘lmagan) ko‘rinishda saqlanadi.
                            </li>
                            <li>
                                <b>Natijalar</b> — har bir qo‘shiqdagi eng
                                yaxshi foizingiz, necha marta chalganingiz va
                                sanalar.
                            </li>
                            <li>
                                <b>Kirish tokeni</b> — ilovada kirganingizda
                                yaratiladi va telefon modeli nomi bilan
                                belgilanadi (masalan, “Pixel 8”), shunda qaysi
                                qurilmadan kirilganini bilasiz.
                            </li>
                        </ul>
                    ),
                },
                {
                    title: 'Qurilmangizda qoladigan ma’lumotlar',
                    body: (
                        <ul>
                            <li>
                                Yozib olgan kuylaringiz, MIDI klaviatura
                                signallari va sozlamalar faqat brauzeringiz yoki
                                telefoningizda qoladi va serverga yuborilmaydi.
                            </li>
                            <li>
                                Pianino tovushlari tezroq ochilishi uchun
                                qurilmaning keshida saqlanadi.
                            </li>
                            <li>
                                Android ilovasi faqat internetga ulanish
                                ruxsatini so‘raydi, iOS ilovasi esa hech qanday
                                ruxsat so‘ramaydi: mikrofon, kamera, joylashuv
                                yoki kontaktlarga kirmaydi.
                            </li>
                        </ul>
                    ),
                },
                {
                    title: 'Cookie va texnik jurnallar',
                    body: (
                        <>
                            <p>
                                Sayt kirgan holatingizni eslab qolish va
                                so‘rovlarni himoyalash uchun zarur
                                cookie’lardan, shuningdek tanlangan mavzu
                                (yorug‘/qorong‘i) uchun cookie’dan foydalanadi.
                                Reklama yoki kuzatuv cookie’lari yo‘q.
                            </p>
                            <p>
                                Server, boshqa saytlardagidek, xatolarni topish
                                va hujumlardan himoyalanish uchun so‘rovlarning
                                texnik jurnalini (IP manzil, vaqt, brauzer turi)
                                yuritadi. Bu jurnallar odatiy tartibda aylanib
                                o‘chib ketadi.
                            </p>
                        </>
                    ),
                },
                {
                    title: 'Ma’lumotlar kimga beriladi',
                    body: (
                        <p>
                            Hech kimga sotilmaydi va berilmaydi. Ma’lumotlar
                            xizmatning o‘z serverida saqlanadi va internet
                            orqali faqat shifrlangan (HTTPS) ulanishda
                            uzatiladi. “Google bilan kirish” va “Apple bilan
                            kirish”da kirish jarayonining o‘zini Google yoki
                            Apple bajaradi va ular o‘z maxfiylik siyosatiga amal
                            qiladi.
                        </p>
                    ),
                },
                {
                    title: 'Hisobni va ma’lumotlarni o‘chirish',
                    body: (
                        <>
                            <p>
                                Ilovada: <b>Profil → Hisobni o‘chirish</b>.
                                Saytda:{' '}
                                <b>Sozlamalar → Profil → Delete account</b>.
                                Yoki {mail} manziliga hisobingiz emaili bilan
                                yozing.
                            </p>
                            <p>
                                Hisob o‘chirilganda ism, email, Google va Apple
                                identifikatorlari, natijalar va barcha kirish
                                tokenlari darhol o‘chiriladi. Batafsil:{' '}
                                {deletePage}.
                            </p>
                        </>
                    ),
                },
                {
                    title: 'Bolalar',
                    body: (
                        <p>
                            Pianino va qo‘shiqlarni hamma kirmasdan ishlata
                            oladi. Hisob ochish uchun foydalanuvchi o‘z
                            mamlakatida bunga yoshi yetgan bo‘lishi yoki ota-ona
                            ruxsatini olgan bo‘lishi kerak. Bola ota-onasiz
                            hisob ochganini bilsangiz, bizga yozing — u
                            o‘chiriladi.
                        </p>
                    ),
                },
                {
                    title: 'O‘zgarishlar va aloqa',
                    body: (
                        <p>
                            Siyosat o‘zgarsa, shu sahifa va yuqoridagi sana
                            yangilanadi. Savollar bo‘lsa: {mail}.
                        </p>
                    ),
                },
            ]}
            english={{
                title: 'Privacy Policy',
                intro: (
                    <>
                        <p>Last updated: {updatedAt}</p>
                        <p>
                            This policy explains what the Piano Simulator
                            website (piano.simulator.uz) and Android and iOS
                            apps (uz.simulator.piano) collect, why, and how to
                            delete it.
                        </p>
                    </>
                ),
                sections: [
                    {
                        title: 'Summary',
                        body: (
                            <ul>
                                <li>
                                    Playing the piano and practising songs works
                                    without an account; nothing about you is
                                    stored on our server in that case.
                                </li>
                                <li>
                                    If you sign in, we store only your name,
                                    email address and your song results.
                                </li>
                                <li>
                                    There are no ads and no analytics or
                                    tracking services. Your data is never sold
                                    or shared.
                                </li>
                                <li>
                                    You can delete your account and all of its
                                    data at any time.
                                </li>
                            </ul>
                        ),
                    },
                    {
                        title: 'What we store when you sign in',
                        body: (
                            <ul>
                                <li>
                                    <b>Name and email address</b> — to identify
                                    your account and show your results.
                                </li>
                                <li>
                                    <b>Google or Apple account ID</b> — if you
                                    use “Sign in with Google” or “Sign in with
                                    Apple”. We receive only your name, email and
                                    this ID; we never ask for contacts, files or
                                    other data. If you hide your email with
                                    Apple, we store the private relay address
                                    Apple gives us.
                                </li>
                                <li>
                                    <b>Password</b> — if you register on the
                                    website with email and password. It is
                                    stored only as a one-way hash.
                                </li>
                                <li>
                                    <b>Results</b> — your best score per song,
                                    how many times you played it, and dates.
                                </li>
                                <li>
                                    <b>Sign-in token</b> — created when you sign
                                    in to the app, labelled with your phone
                                    model (e.g. “Pixel 8”).
                                </li>
                            </ul>
                        ),
                    },
                    {
                        title: 'Data that stays on your device',
                        body: (
                            <ul>
                                <li>
                                    Your recordings, MIDI keyboard input and
                                    settings stay in your browser or phone and
                                    are never uploaded.
                                </li>
                                <li>
                                    Piano sounds are cached on the device so
                                    they load faster.
                                </li>
                                <li>
                                    The Android app requests only internet
                                    access and the iOS app requests no
                                    permissions: neither uses the microphone,
                                    camera, location or contacts.
                                </li>
                            </ul>
                        ),
                    },
                    {
                        title: 'Cookies and server logs',
                        body: (
                            <p>
                                The website uses essential cookies to keep you
                                signed in and to protect forms, plus one cookie
                                for your light/dark theme. There are no
                                advertising or tracking cookies. Like any web
                                server, ours keeps technical request logs (IP
                                address, time, browser type) to fix errors and
                                prevent abuse; they are rotated out routinely.
                            </p>
                        ),
                    },
                    {
                        title: 'Sharing',
                        body: (
                            <p>
                                We do not sell or share your data with anyone.
                                It is stored on the service’s own server and
                                always sent over encrypted HTTPS connections.
                                With “Sign in with Google” or “Sign in with
                                Apple”, the sign-in itself is handled by Google
                                or Apple under their own privacy policies.
                            </p>
                        ),
                    },
                    {
                        title: 'Deleting your account and data',
                        body: (
                            <>
                                <p>
                                    In the app: <b>Profile → Delete account</b>.
                                    On the website:{' '}
                                    <b>Settings → Profile → Delete account</b>.
                                    Or email {mail} from your account’s address.
                                </p>
                                <p>
                                    Deleting the account immediately removes
                                    your name, email, Google and Apple IDs,
                                    results and all sign-in tokens. Details:{' '}
                                    {deletePage}.
                                </p>
                            </>
                        ),
                    },
                    {
                        title: 'Children',
                        body: (
                            <p>
                                Anyone can play and practise without an account.
                                To create an account you must be old enough to
                                do so in your country or have a parent’s
                                permission. If you learn that a child created an
                                account without permission, contact us and we
                                will delete it.
                            </p>
                        ),
                    },
                    {
                        title: 'Changes and contact',
                        body: (
                            <p>
                                If this policy changes, this page and the date
                                above will be updated. Questions: {mail}.
                            </p>
                        ),
                    },
                ],
            }}
        />
    );
}
