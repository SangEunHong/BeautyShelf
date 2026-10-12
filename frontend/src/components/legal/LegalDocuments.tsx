export type AgreementKind = 'terms' | 'collection' | 'marketing' | 'all';

export function TermsDocument() {
  return (
    <div className="legal-document">
      <section><h2>제1조 목적</h2><p>이 약관은 BeautyShelf가 제공하는 화장품 보유·사용기한 관리 서비스의 이용 조건과 이용자 및 운영자의 권리·의무를 정합니다.</p></section>
      <section><h2>제2조 용어 및 서비스의 내용</h2><p>“제품”은 이용자가 등록한 화장품 등의 공통 정보이고, “보유분”은 같은 제품이라도 유통기한·개봉일·상태를 각각 관리하는 단위입니다. BeautyShelf는 웹 서비스와 선택적으로 연결한 카카오톡 챗봇을 제공합니다.</p></section>
      <section><h2>제3조 회원가입 및 계정 관리</h2><p>일반 회원은 이메일 인증과 필수 동의 후 가입하며 이메일과 비밀번호로 로그인합니다. 카카오 로그인은 별도의 연동 절차를 따릅니다. 이용자는 자신의 계정 정보를 안전하게 관리하고 변경 사항을 확인해야 합니다.</p></section>
      <section><h2>제4조 서비스 제공</h2><p>서비스는 제품·보유분 등록과 조회, 유통기한 및 개봉 후 사용기한 계산, 상태 기록, 알림, 이용 통계, 이미지 검색, 사진 속 제품 정보 인식 및 선택적 카카오 연동 기능을 제공합니다. 일부 기능은 외부 서비스의 이용 가능 상태에 따라 제한될 수 있습니다.</p></section>
      <section><h2>제5조 이용자가 등록한 정보</h2><p>이용자는 제품명, 날짜, 상태, 메모 등을 정확하게 입력하고 필요한 경우 수정할 수 있습니다. 서비스의 권장 사용기한과 알림은 입력 정보와 계산 규칙에 따른 관리 편의 정보입니다. 제품의 실제 안전성이나 의학적 사용 가능성을 보증하는 판단으로 사용해서는 안 됩니다.</p></section>
      <section><h2>제6조 외부 서비스 연동</h2><p>이메일 인증에는 Gmail API, 카카오 로그인·챗봇·제품 이미지 검색에는 Kakao API, 사진 속 문자 인식에는 Google Cloud Vision이 사용됩니다. 각 기능을 이용할 때 필요한 데이터가 해당 서비스로 전달될 수 있으며 구체적인 항목은 개인정보 처리방침에 안내합니다.</p></section>
      <section><h2>제7조 이용자의 의무</h2><p>이용자는 타인의 계정을 무단으로 사용하거나 서비스 운영을 방해해서는 안 됩니다. 등록한 정보에 타인의 개인정보를 불필요하게 포함하지 않도록 주의해 주세요.</p></section>
      <section><h2>제8조 이용 제한</h2><p>계정 도용, 반복적인 서비스 남용 등 정상적인 운영을 방해하는 행위가 확인되면 계정 이용을 제한할 수 있습니다. 제한 사유와 해제 여부는 실제 상황에 따라 검토합니다.</p></section>
      <section><h2>제9조 회원탈퇴</h2><p>회원은 서비스에서 탈퇴를 요청할 수 있습니다. 탈퇴 시 계정과 연결된 데이터의 처리 및 재가입 제한 기록에 대해서는 개인정보 처리방침을 확인해 주세요.</p></section>
      <section><h2>제10조 서비스 변경·중단</h2><p>운영상 필요한 경우 기능을 변경하거나 중단할 수 있습니다. 이용에 중요한 영향이 있는 변경은 서비스에서 안내하도록 노력합니다.</p></section>
      <section><h2>제11조 책임의 범위</h2><p>서비스는 이용자가 입력한 정보와 외부 서비스의 응답을 토대로 관리 기능을 제공합니다. 입력 오류나 외부 서비스 장애로 표시가 달라질 수 있으므로 중요한 사용 결정은 제품 표시와 실제 상태를 함께 확인해 주세요. 관계 법령에 따른 책임까지 배제하지 않습니다.</p></section>
      <section><h2>제12조 약관 변경</h2><p>약관을 변경할 때에는 변경 내용과 적용 시점을 서비스에 안내합니다. 필요한 경우 변경된 내용에 대한 동의를 다시 요청할 수 있습니다.</p></section>
    </div>
  );
}

export function CollectionConsentDocument({ accountType }: { accountType: 'LOCAL' | 'KAKAO' }) {
  return (
    <div className="legal-document">
      <p>{accountType === 'LOCAL' ? '일반 이메일 회원가입' : '카카오 계정 이용'}을 위해 다음 정보를 수집·이용합니다. 선택 마케팅 동의는 아래 필수 동의와 별개입니다.</p>
      <div className="legal-table-scroll"><table><tbody>
        <tr><th scope="row">수집·이용 목적</th><td>회원 식별과 로그인, 계정 관리, 제품 관리 서비스 제공</td></tr>
        <tr><th scope="row">필수 항목</th><td>{accountType === 'LOCAL'
          ? '이메일, 비밀번호(원문이 아닌 단방향 해시), 이름, 닉네임, 필수 동의 여부와 동의 시각'
          : '카카오 사용자 식별자, 카카오에서 제공받은 이메일(제공되는 경우)·닉네임, 서비스 내부 계정 정보와 필수 동의 여부·시각. 이메일이 제공되지 않으면 내부 식별용 대체 주소가 생성됩니다.'}</td></tr>
        <tr><th scope="row">보유·이용 기간</th><td>회원 가입 기간 동안 보유하고 탈퇴 시 계정 정보를 삭제합니다. 탈퇴 후 재가입 제한을 위한 {accountType === 'LOCAL' ? '이메일' : '이메일 또는 카카오 사용자'} 식별자 해시는 설정된 제한 기간(기본 7일) 동안 별도로 보관한 뒤 정기 정리합니다.</td></tr>
        <tr><th scope="row">동의 거부</th><td>동의를 거부할 수 있으나, 위 정보는 현재 {accountType === 'LOCAL' ? '일반 회원가입' : '카카오 계정 이용'}에 필요하여 가입이 제한됩니다.</td></tr>
      </tbody></table></div>
      <p>이용 중 직접 등록하는 제품 정보와 선택적으로 사용하는 카카오·OCR 기능의 처리 내용은 별도 공개된 개인정보 처리방침에서 확인할 수 있습니다.</p>
    </div>
  );
}

export function MarketingConsentDocument() {
  return (
    <div className="legal-document">
      <div className="legal-table-scroll"><table><tbody>
        <tr><th scope="row">목적</th><td>향후 BeautyShelf의 새 기능이나 이벤트 소식을 안내하기 위한 선택 동의입니다. 현재 마케팅 메시지 발송 기능은 운영하지 않습니다.</td></tr>
        <tr><th scope="row">이용 항목</th><td>이메일, 마케팅 동의 여부와 동의 시각</td></tr>
        <tr><th scope="row">수신 채널</th><td>향후 이메일 안내에 한합니다. 현재 서비스 내 알림을 마케팅 발송 채널로 사용하지 않습니다.</td></tr>
        <tr><th scope="row">보유·이용 기간</th><td>동의 철회 또는 회원탈퇴 시까지. 동의를 해제하면 현재 동의 시각도 삭제됩니다.</td></tr>
        <tr><th scope="row">동의 거부·철회</th><td>선택 사항이며 동의하지 않아도 기본 서비스를 이용할 수 있습니다. 동의 철회는 개인정보 문의처로 요청할 수 있습니다.</td></tr>
      </tbody></table></div>
      <p>가입 인증번호, 비밀번호 재설정 등 계정 이용에 필요한 메일과 제품 기한 알림은 마케팅 안내가 아닙니다.</p>
    </div>
  );
}

export function AgreementDocument({ kind, accountType }: { kind: AgreementKind; accountType: 'LOCAL' | 'KAKAO' }) {
  if (kind === 'all') return (
    <div className="legal-agreements-all">
      <section><h3>1. 이용약관</h3><TermsDocument /></section>
      <section><h3>2. 개인정보 수집·이용 동의</h3><CollectionConsentDocument accountType={accountType} /></section>
      <section><h3>3. 마케팅 정보 수신 동의</h3><MarketingConsentDocument /></section>
    </div>
  );
  if (kind === 'terms') return <TermsDocument />;
  if (kind === 'collection') return <CollectionConsentDocument accountType={accountType} />;
  return <MarketingConsentDocument />;
}

export function PrivacyDocument() {
  return (
    <div className="legal-document">
      <p>시행일: 2026.10.07</p>
      <section><h2>1. 개인정보 처리 목적</h2><p>BeautyShelf는 회원가입·로그인·계정 복구, 제품과 보유분 관리, 사용기한 계산·알림·통계, 선택적인 카카오 연동과 사진 문자 인식을 위해 정보를 처리합니다.</p></section>
      <section><h2>2. 처리하는 정보</h2>
        <div className="legal-table-scroll"><table><thead><tr><th scope="col">상황</th><th scope="col">처리 항목</th></tr></thead><tbody>
          <tr><td>일반 회원가입</td><td>이메일, 단방향 해시된 비밀번호, 이름, 닉네임, 필수·선택 동의 여부와 동의 시각</td></tr>
          <tr><td>이메일 인증·계정 복구</td><td>이메일, 인증번호 해시, 인증 목적·시각·시도 횟수, 비밀번호 재설정 토큰 해시</td></tr>
          <tr><td>카카오 연동·챗봇 이용</td><td>카카오 제공 식별자·이메일·닉네임, 연결 시각, 챗봇 식별자·발화·의도·응답 기록. 카카오에서 이메일을 제공받지 못하면 서비스 내부의 계정 구분용 식별값을 생성하며, 이는 메일 발송 주소로 사용하지 않습니다.</td></tr>
          <tr><td>서비스 이용</td><td>제품명·브랜드·종류·이미지 주소·메모, 보유분의 유통기한·개봉일·상태·보관 위치, 알림 내용과 읽음 여부, 알림 설정, OCR 호출 시각·성공 여부·인식 필드 수·소요 시간·오류 코드</td></tr>
          <tr><td>운영 기록</td><td>관리자 작업의 담당자 이름·이메일과 작업 대상·내용·시각, 탈퇴 후 재가입 제한을 위한 이메일 또는 카카오 식별자의 해시</td></tr>
        </tbody></table></div>
      </section>
      <section><h2>3. 보유기간과 탈퇴 시 처리</h2><p>회원 계정과 그 계정에 연결된 제품·보유분·알림·설정·OCR 사용 기록·카카오 연결·챗봇 대화·비밀번호 재설정 기록은 탈퇴 처리 시 삭제합니다. 해당 계정 이메일의 인증 기록도 삭제합니다. 재가입 제한을 위한 식별자 해시는 설정된 제한 기간(기본 7일) 동안 별도로 보관하며 기간이 지나면 정기 정리 작업의 대상이 됩니다.</p><p>계정과 연결되지 않은 챗봇 대화, 미가입 이메일의 인증 기록 및 관리자 감사 기록은 계정 탈퇴 시 함께 삭제되는 기록에 포함되지 않습니다.</p></section>
      <section><h2>4. 파기 방법</h2><p>회원탈퇴 시 계정과 연결된 전자적 기록을 데이터베이스에서 삭제합니다. 재가입 제한을 위한 식별자 해시는 제한 기간이 지난 뒤 정기 정리 작업으로 삭제합니다. 백업본의 처리 방식은 별도 운영 정책에 따릅니다.</p></section>
      <section><h2>5. 개인정보의 제3자 제공</h2><p>BeautyShelf는 이용자 정보를 판매하거나 서비스 목적과 관계없이 임의로 제공하지 않습니다. 이용자가 외부 연동 기능을 사용할 때 전달되는 항목은 아래 외부 서비스 연동 항목에서 안내합니다.</p></section>
      <section><h2>6. 개인정보 처리업무에 이용하는 외부 서비스</h2><p>웹 서비스 제공에 Vercel, 백엔드와 데이터베이스 운영에 Railway, 인증·계정 복구 이메일 발송에 Google Gmail API를 이용합니다. 카카오 연동과 Google Cloud Vision을 이용하는 기능의 전달 항목은 아래에 안내합니다.</p></section>
      <section><h2>7. 개인정보의 국외 이전</h2><p>외부 서비스가 실제로 정보를 처리하는 위치는 각 서비스의 운영 환경에 따릅니다.</p></section>
      <section><h2>8. 외부 서비스 연동과 전달 정보</h2>
        <div className="legal-table-scroll"><table><thead><tr><th scope="col">서비스</th><th scope="col">기능과 전달 정보</th></tr></thead><tbody>
          <tr><td>Google Gmail API</td><td>인증·복구 메일 발송 시 수신 이메일 주소, 제목 및 인증번호가 포함된 본문</td></tr>
          <tr><td>Kakao OAuth</td><td>로그인 시 인가 코드와 설정된 앱 인증 정보로 토큰을 요청하고, 카카오로부터 사용자 식별자·이메일·닉네임을 조회합니다. 탈퇴 시 연결 해제 요청을 보냅니다.</td></tr>
          <tr><td>Kakao 챗봇</td><td>챗봇 식별자·발화 내용과 요청한 제품 조회 결과 또는 등록 결과가 카카오톡 대화에 표시됩니다.</td></tr>
          <tr><td>Kakao 이미지 검색</td><td>이용자가 입력한 브랜드와 제품명이 검색어로 전달됩니다. 색상명, 계정 이메일, 닉네임은 검색어 생성에 사용하지 않습니다.</td></tr>
          <tr><td>Google Cloud Vision</td><td>OCR 기능을 선택하면 업로드한 이미지가 문자 인식을 위해 전송됩니다. 원본 이미지와 인식된 원문 텍스트는 BeautyShelf의 OCR 사용 기록에 저장하지 않습니다.</td></tr>
          <tr><td>외부 제품 이미지 서버</td><td>제품 이미지 URL을 선택할 때 해당 이미지의 접근 가능 여부를 확인하기 위한 요청이 발생할 수 있습니다.</td></tr>
        </tbody></table></div>
      </section>
      <section><h2>9. 정보주체의 권리와 행사 방법</h2><p>이용자는 마이페이지에서 제공되는 범위의 계정·제품 정보를 확인하고 수정하거나 회원탈퇴를 요청할 수 있습니다. 마케팅 동의 철회나 직접 처리할 수 없는 개인정보 열람·정정·삭제·처리정지 요청은 아래 개인정보 문의처로 보내주세요. 요청 내용을 확인한 뒤 처리 방법을 안내합니다.</p></section>
      <section><h2>10. 안전성 확보</h2><p>비밀번호와 인증번호는 원문이 아닌 해시 형태로 저장합니다. 인증 요청 제한, 계정별 접근 제어, 인증 토큰 만료와 폐기 기능을 운영합니다. 이러한 조치가 모든 위험의 제거를 보장하지는 않습니다.</p></section>
      <section><h2>11. 개인정보 문의처</h2><p>개인정보 관련 문의 및 권리 행사 요청: <a href="mailto:gim280780@gmail.com">gim280780@gmail.com</a></p></section>
      <section><h2>12. 처리방침 변경</h2><p>처리방침이 변경되는 경우 적용 전에 변경 내용과 적용 시점을 서비스 내 공지 등을 통해 안내합니다.</p></section>
    </div>
  );
}
