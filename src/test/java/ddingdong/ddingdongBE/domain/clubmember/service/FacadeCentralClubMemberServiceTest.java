package ddingdong.ddingdongBE.domain.clubmember.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ddingdong.ddingdongBE.common.exception.PersistenceException.ResourceNotFound;
import ddingdong.ddingdongBE.common.fixture.ClubFixture;
import ddingdong.ddingdongBE.common.fixture.ClubMemberFixture;
import ddingdong.ddingdongBE.common.fixture.FormFixture;
import ddingdong.ddingdongBE.common.fixture.UserFixture;
import ddingdong.ddingdongBE.common.support.TestContainerSupport;
import ddingdong.ddingdongBE.domain.club.entity.Club;
import ddingdong.ddingdongBE.domain.club.entity.Position;
import ddingdong.ddingdongBE.domain.club.repository.ClubRepository;
import ddingdong.ddingdongBE.domain.club.service.ClubService;
import ddingdong.ddingdongBE.domain.clubmember.entity.ClubMember;
import ddingdong.ddingdongBE.domain.clubmember.repository.ClubMemberRepository;
import ddingdong.ddingdongBE.domain.clubmember.service.dto.command.CreateClubMemberCommand;
import ddingdong.ddingdongBE.domain.clubmember.service.dto.command.UpdateClubMemberCommand;
import ddingdong.ddingdongBE.domain.clubmember.service.dto.command.UpdateClubMemberListCommand;
import ddingdong.ddingdongBE.domain.form.entity.Form;
import ddingdong.ddingdongBE.domain.form.entity.MemberRegisterMode;
import ddingdong.ddingdongBE.domain.form.repository.FormRepository;
import ddingdong.ddingdongBE.domain.form.service.FacadeCentralFormService;
import ddingdong.ddingdongBE.domain.formapplication.repository.FormApplicationRepository;
import ddingdong.ddingdongBE.domain.user.entity.User;
import ddingdong.ddingdongBE.domain.user.repository.UserRepository;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MultipartFile;

@SpringBootTest
class FacadeCentralClubMemberServiceTest extends TestContainerSupport {

    @Autowired
    private FacadeCentralClubMemberService facadeCentralClubMemberService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ClubRepository clubRepository;
    @Autowired
    private ClubMemberRepository clubMemberRepository;
    @Autowired
    private ClubMemberService clubMemberService;
    @Autowired
    private ClubService clubService;
    @Autowired
    private FormRepository formRepository;
    @Autowired
    private FormApplicationRepository formApplicationRepository;
    @Autowired
    private FacadeCentralFormService facadeCentralFormService;

    @DisplayName("엑셀 파일을 통해 동아리원 명단을 수정한다.")
    @Test
    void updateAllClubMemberList() throws IOException {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);

        ClubMember member1 = ClubMember.builder().club(savedClub).name("기존멤버1").build();
        ClubMember member2 = ClubMember.builder().club(savedClub).name("기존멤버2").build();
        ClubMember member3 = ClubMember.builder().club(savedClub).name("기존멤버3").build();

        List<ClubMember> existingMembers = clubMemberRepository.saveAll(
                List.of(member1, member2, member3));
        club.addClubMembers(existingMembers);

        // 엑셀 파일 생성 (기존 멤버 중 1, 2번만 유지하고 3번 삭제)
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Members");
        Row header = sheet.createRow(0);
        header.createCell(0).setCellValue("id");
        header.createCell(1).setCellValue("이름");
        header.createCell(2).setCellValue("학번");
        header.createCell(3).setCellValue("연락처");
        header.createCell(4).setCellValue("비교(임원진) - 영어만");
        header.createCell(5).setCellValue("학과(부)");

        // 기존 멤버 1번만 유지
        Row row1 = sheet.createRow(1);
        row1.createCell(0).setCellValue(existingMembers.get(0).getId());
        row1.createCell(1).setCellValue("수정된멤버1");
        row1.createCell(2).setCellValue("60001234");
        row1.createCell(3).setCellValue("010-1234-5678");
        row1.createCell(4).setCellValue("MEMBER");
        row1.createCell(5).setCellValue("컴퓨터공학과");

        // 기존 멤버 2번만 유지
        Row row2 = sheet.createRow(2);
        row2.createCell(0).setCellValue(existingMembers.get(1).getId());
        row2.createCell(1).setCellValue("수정된멤버2");
        row2.createCell(2).setCellValue("60002345");
        row2.createCell(3).setCellValue("010-2345-6789");
        row2.createCell(4).setCellValue("MEMBER");
        row2.createCell(5).setCellValue("컴퓨터공학과");

        workbook.write(out);
        workbook.close();

        ByteArrayInputStream in = new ByteArrayInputStream(out.toByteArray());
        MultipartFile validExcelFile = new MockMultipartFile(
                "file",
                "valid_excel.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                in
        );

        UpdateClubMemberListCommand command = UpdateClubMemberListCommand.builder()
                .userId(savedUser.getId())
                .clubMemberListFile(validExcelFile)
                .build();

        // when
        facadeCentralClubMemberService.updateMemberList(command);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findAll();
        assertThat(remainingMembers).hasSize(2); // member3는 soft delete됨
        assertThat(remainingMembers)
                .extracting(ClubMember::getName)
                .containsExactlyInAnyOrder("수정된멤버1", "수정된멤버2");
    }

    @DisplayName("지원자 연동 후 엑셀로 명단을 업데이트하면 엑셀에 적힌 인원만 동아리원으로 남는다.")
    @Test
    void updateMemberListAfterRegisterApplicant() throws IOException {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club existingClub = ClubFixture.createClub(savedUser);
        existingClub.addClubMember(ClubMemberFixture.createClubMember(existingClub));
        Club savedClub = clubRepository.save(existingClub);

        Form savedForm = formRepository.save(FormFixture.createForm(savedClub));
        formApplicationRepository.save(FormFixture.createFormApplicationFinalPass(savedForm));
        facadeCentralFormService.registerApplicantAsMember(savedUser.getId(), savedForm.getId(),
                MemberRegisterMode.REPLACE);

        ByteArrayOutputStream excelOutputStream = new ByteArrayOutputStream();
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Members");
            sheet.createRow(0).createCell(0).setCellValue("식별자(수정X)");
            Row memberRow = sheet.createRow(1);
            memberRow.createCell(1).setCellValue("엑셀멤버");
            memberRow.createCell(2).setCellValue("60201234");
            memberRow.createCell(3).setCellValue("010-9999-8888");
            memberRow.createCell(4).setCellValue("MEMBER");
            memberRow.createCell(5).setCellValue("경영학과");
            workbook.write(excelOutputStream);
        }
        MultipartFile clubMemberListFile = new MockMultipartFile(
                "file",
                "club_members.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                excelOutputStream.toByteArray()
        );
        UpdateClubMemberListCommand command = UpdateClubMemberListCommand.builder()
                .userId(savedUser.getId())
                .clubMemberListFile(clubMemberListFile)
                .build();

        // when
        facadeCentralClubMemberService.updateMemberList(command);

        // then
        List<ClubMember> remainingMembers = clubMemberRepository.findByClubId(savedClub.getId());
        assertThat(remainingMembers)
                .extracting(ClubMember::getName)
                .containsExactly("엑셀멤버");
    }

    @DisplayName("동아리원 정보를 수정한다.")
    @Test
    void updateAll() {
        //given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        ClubMember savedClubMember = clubMemberRepository.save(
                ClubMemberFixture.createClubMember(savedClub));

        UpdateClubMemberCommand command = getUpdateClubMemberCommand(savedUser, savedClubMember);

        //when
        facadeCentralClubMemberService.update(command);

        //then
        ClubMember updatedClubMember = clubMemberService.getById(savedClubMember.getId());

        assertThat(updatedClubMember.getName()).isEqualTo(command.name());
        assertThat(updatedClubMember.getPhoneNumber()).isEqualTo(command.phoneNumber());
        assertThat(updatedClubMember.getStudentNumber()).isEqualTo(command.studentNumber());
        assertThat(updatedClubMember.getPosition()).isEqualTo(command.position());
        assertThat(updatedClubMember.getDepartment()).isEqualTo(command.department());
    }

    @DisplayName("동아리에 속해있지 않은 멤버를 수정하면 예외를 발생시킨다.")
    @Test
    void updateWhenOtherClubLeader() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        ClubMember savedClubMember = clubMemberRepository.save(
                ClubMemberFixture.createClubMember(savedClub));

        User otherUser = userRepository.save(UserFixture.createClubUser("otherClub", "1234"));
        clubRepository.save(ClubFixture.createClub(otherUser));

        UpdateClubMemberCommand command = getUpdateClubMemberCommand(otherUser, savedClubMember);

        // when & then
        assertThatThrownBy(() -> facadeCentralClubMemberService.update(command))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(clubMemberService.getById(savedClubMember.getId()).getName())
                .isEqualTo(savedClubMember.getName());
    }

    @DisplayName("동아리원을 개별 삭제할 수 있다.")
    @Test
    void deleteClubMember() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        ClubMember savedClubMember = clubMemberRepository.save(
                ClubMemberFixture.createClubMember(savedClub));
        ClubMember found = clubMemberService.getById(savedClubMember.getId());

        //when
        facadeCentralClubMemberService.delete(savedUser.getId(), savedClubMember.getId());

        //then
        assertThat(found).isNotNull();
        assertThatThrownBy(() -> clubMemberService.getById(savedClubMember.getId()))
                .isInstanceOf(ResourceNotFound.class);
    }

    @DisplayName("자신의 동아리에 속해있지 않은 동아리원을 삭제한다면, 예외를 발생시킨다.")
    @Test
    void deleteClubMemberNotAuth() {
        // given
        User user = UserFixture.createClubUser();
        User savedUser = userRepository.save(user);
        Club club = ClubFixture.createClub(savedUser);
        Club savedClub = clubRepository.save(club);
        ClubMember clubMember = ClubMemberFixture.createClubMember(savedClub);
        ClubMember savedClubMember = clubMemberRepository.save(clubMember);
        clubMemberService.getById(savedClubMember.getId());

        User otherUser = UserFixture.createClubUser();
        User savedOtherUser = userRepository.save(otherUser);
        Club other = ClubFixture.createClub(savedOtherUser);
        Club savedOther = clubRepository.save(other);

        // when & then
        assertThatThrownBy(() -> facadeCentralClubMemberService.delete(savedOther.getId(),
                savedClubMember.getId()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @DisplayName("동아리원을 개별 생성할 수 있다.")
    @Test
    void create() {
        // given
        User savedUser = userRepository.save(UserFixture.createClubUser());
        Club savedClub = clubRepository.save(ClubFixture.createClub(savedUser));
        CreateClubMemberCommand command = getCreateClubMemberCommand(savedUser);

        // when
        facadeCentralClubMemberService.create(command);

        // then
        Club found = clubService.getById(savedClub.getId());
        List<ClubMember> clubMembers = found.getClubMembers().stream()
                .filter(clubMember -> Objects.equals(clubMember.getName(), "김철수"))
                .toList();
        assertThat(clubMembers).isNotEmpty();
    }

    @DisplayName("동아리가 없는 사람이 동아리원을 생성하면 예외를 발생시킨다.")
    @Test
    void createWhenUserHasNoClub() {
        // given
        User otherUser = userRepository.save(UserFixture.createClubUser());
        CreateClubMemberCommand command = getCreateClubMemberCommand(otherUser);

        // when & then
        assertThatThrownBy(() -> facadeCentralClubMemberService.create(command))
                .isInstanceOf(ResourceNotFound.class);
    }

    @Disabled("TODO: 권한 검증 로직 추가 후 활성화: 예외 타입은 정책 확정 후 변경")
    @DisplayName("일반 부원이 동아리원을 생성하면 예외를 발생시킨다.")
    @Test
    void createWhenUserHasNoAuth() {
        // given
        User savedUser = userRepository.save(UserFixture.createGeneralUser());
        clubRepository.save(ClubFixture.createClub(savedUser));

        CreateClubMemberCommand command = getCreateClubMemberCommand(savedUser);

        // when & then
        assertThatThrownBy(() -> facadeCentralClubMemberService.create(command))
                .isInstanceOf(AccessDeniedException.class);
    }

    private CreateClubMemberCommand getCreateClubMemberCommand(User savedUser) {
        return CreateClubMemberCommand.builder()
                .userId(savedUser.getId())
                .name("김철수")
                .studentNumber("60191234")
                .phoneNumber("010-1234-5678")
                .position(Position.MEMBER)
                .department("컴퓨터공학과")
                .build();
    }

    private UpdateClubMemberCommand getUpdateClubMemberCommand(User user, ClubMember savedClubMember) {
        return UpdateClubMemberCommand.builder()
                .userId(user.getId())
                .clubMemberId(savedClubMember.getId())
                .name("test")
                .phoneNumber("010-1234-5678")
                .studentNumber("60001234")
                .position(Position.LEADER)
                .department("test").build();
    }
}
