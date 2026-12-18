import LegalPage, { Mail } from '@/components/piano/legal-page';
import TextLink from '@/components/text-link';
import { privacy } from '@/routes';
import { edit as profileEdit } from '@/routes/profile';

export default function DeleteAccount({
    contactEmail,
}: {
    contactEmail: string | null;
}) {
    const mail = <Mail address={contactEmail} />;

    return (
        <LegalPage
            title="Hisobni o‘chirish"
            intro={
                <p>
                    Piano Simulator hisobingizni (sayt, Android va iOS ilovalari
                    uchun bitta) va unga tegishli barcha ma’lumotlarni quyidagi
                    usullardan biri bilan o‘chirishingiz mumkin.
                </p>
            }
            sections={[
                {
                    title: '1. Ilovada (Android yoki iOS)',
                    body: (
                        <ul>
                            <li>
                                Ilovani oching va yuqori o‘ngdagi profil
                                belgisini bosing.
                            </li>
                            <li>
                                <b>Hisobni o‘chirish</b> tugmasini bosing va
                                tasdiqlang.
                            </li>
                        </ul>
                    ),
                },
                {
                    title: '2. Saytda',
                    body: (
                        <ul>
                            <li>piano.simulator.uz saytiga kiring.</li>
                            <li>
                                <TextLink href={profileEdit()}>
                                    Sozlamalar → Profil
                                </TextLink>{' '}
                                sahifasida <b>Delete account</b> tugmasini
                                bosing va parolingizni kiriting.
                            </li>
                            <li>
                                Hisobni ilovada Google yoki Apple orqali ochgan
                                bo‘lsangiz va saytda parolingiz bo‘lmasa, 1-
                                yoki 3-usuldan foydalaning.
                            </li>
                        </ul>
                    ),
                },
                {
                    title: '3. Email orqali',
                    body: (
                        <p>
                            Hisobingiz email manzilidan {mail} ga “Hisobni
                            o‘chirish” mavzusida xat yozing. Hisob 7 kun ichida
                            o‘chiriladi va sizga javob yuboriladi.
                        </p>
                    ),
                },
                {
                    title: 'Nima o‘chiriladi',
                    body: (
                        <>
                            <p>
                                Darhol va butunlay: ism, email manzil, parol
                                xeshi, Google va Apple hisobi identifikatorlari,
                                barcha qo‘shiq natijalari va barcha
                                qurilmalardagi kirish tokenlari. Hech narsa
                                alohida saqlanib qolmaydi.
                            </p>
                            <p>
                                Faqat serverning texnik jurnallari (IP manzil va
                                so‘rov vaqti) odatiy tartibda aylanib o‘chib
                                ketguncha qoladi. Batafsil:{' '}
                                <TextLink href={privacy()}>
                                    Maxfiylik siyosati
                                </TextLink>
                                .
                            </p>
                        </>
                    ),
                },
            ]}
            english={{
                title: 'Delete your account',
                intro: (
                    <p>
                        You can delete your Piano Simulator account (one account
                        for the website and the Android and iOS apps) and all of
                        its data in any of these ways.
                    </p>
                ),
                sections: [
                    {
                        title: '1. In the app (Android or iOS)',
                        body: (
                            <ul>
                                <li>
                                    Open the app and tap the profile icon in the
                                    top right corner.
                                </li>
                                <li>
                                    Tap <b>Delete account</b> (“Hisobni
                                    o‘chirish”) and confirm.
                                </li>
                            </ul>
                        ),
                    },
                    {
                        title: '2. On the website',
                        body: (
                            <ul>
                                <li>Sign in at piano.simulator.uz.</li>
                                <li>
                                    Open{' '}
                                    <TextLink href={profileEdit()}>
                                        Settings → Profile
                                    </TextLink>
                                    , press <b>Delete account</b> and enter your
                                    password.
                                </li>
                                <li>
                                    If you created the account in the app with
                                    Google or Apple and have no website
                                    password, use option 1 or 3.
                                </li>
                            </ul>
                        ),
                    },
                    {
                        title: '3. By email',
                        body: (
                            <p>
                                Email {mail} from your account’s address with
                                the subject “Delete account”. The account is
                                deleted within 7 days and you get a reply.
                            </p>
                        ),
                    },
                    {
                        title: 'What is deleted',
                        body: (
                            <>
                                <p>
                                    Immediately and permanently: your name,
                                    email address, password hash, Google and
                                    Apple account IDs, all song results and the
                                    sign-in tokens on every device. Nothing is
                                    kept.
                                </p>
                                <p>
                                    Only the server’s technical logs (IP address
                                    and request time) remain until they are
                                    routinely rotated out. See the{' '}
                                    <TextLink href={privacy()}>
                                        Privacy Policy
                                    </TextLink>
                                    .
                                </p>
                            </>
                        ),
                    },
                ],
            }}
        />
    );
}
