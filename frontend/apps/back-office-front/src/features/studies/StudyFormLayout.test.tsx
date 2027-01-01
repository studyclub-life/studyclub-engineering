import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { EMPTY_FORM, type StudyFormValues } from '@/features/studies/form-schema';
import { StudyForm, useStudyForm } from '@/features/studies/StudyForm';

function Harness({ initial }: { initial: Partial<StudyFormValues> }) {
  const { value, errors, change } = useStudyForm({ ...EMPTY_FORM, ...initial });
  return <StudyForm value={value} errors={errors} onChange={change} afterKind={<p>복제할 스터디</p>} />;
}

function expectInOrder(labels: string[]) {
  const text = document.body.textContent ?? '';
  let from = 0;
  for (const label of labels) {
    const at = text.indexOf(label, from);
    expect(at, label).toBeGreaterThanOrEqual(0);
    from = at + label.length;
  }
}

const AFTER_ZONE = [
  '모집 정원',
  '모집 마감일',
  '진행 시작일',
  '진행 종료일',
  '상세 설명',
  '썸네일',
  '디스코드',
  '드라이브',
];

describe('스터디 입력 폼', () => {
  it('스터디는 확정한 순서로 칸을 놓는다', () => {
    render(<Harness initial={{ kind: 'STUDY' }} />);

    expectInOrder([
      '스터디 종류',
      '복제할 스터디',
      '카테고리',
      '스터디 제목',
      '한 줄 소개',
      '진행 일정',
      '모집 시간대',
      '입력 일시 기준은 ',
      '킥오프 일자',
      '킥오프 시각',
      ...AFTER_ZONE,
    ]);
    expect(screen.queryByText('프로그램 제목')).not.toBeInTheDocument();
  });

  it('클럽은 카테고리와 스터디 제목 사이에 프로그램 제목을 받고 킥오프가 없다', () => {
    render(<Harness initial={{ kind: 'CLUB' }} />);

    expectInOrder([
      '카테고리',
      '프로그램 제목',
      '스터디 제목',
      '진행 일정',
      ...AFTER_ZONE,
    ]);
    expect(screen.queryByText('킥오프 일자')).not.toBeInTheDocument();
    expect(screen.queryByText(/입력 일시 기준은/)).not.toBeInTheDocument();
    // 클럽은 항상 「한국 미국 동시」라 고르는 칸이 없다
    expect(screen.queryByText('모집 시간대')).not.toBeInTheDocument();
  });

  it('시간대는 문장 없이 한 줄로 밝힌다', () => {
    render(<Harness initial={{}} />);

    expect(screen.getByText('입력 일시 기준은 한국 · 서울입니다.')).toBeInTheDocument();
    expect(screen.queryByText(/헤더 시간대 기준/)).not.toBeInTheDocument();
  });

  it('진행 시작일 달력은 킥오프 전날을 막고 당일은 고를 수 있다', () => {
    // 달력은 오늘의 달이나 그 뒤를 연다 — 고정한 날짜는 지나면 칸이 없다
    const today = new Date();
    const kickoff = new Date(today.getFullYear(), today.getMonth() + 1, 14);
    const year = kickoff.getFullYear();
    const month = kickoff.getMonth() + 1;
    render(<Harness initial={{ kickoffAt: `${year}-${String(month).padStart(2, '0')}-14` }} />);

    fireEvent.click(screen.getByRole('button', { name: '진행 시작일 달력 열기' }));

    expect(screen.getByRole('button', { name: new RegExp(`${year}년 ${month}월 13일`) })).toBeDisabled();
    expect(screen.getByRole('button', { name: new RegExp(`${year}년 ${month}월 14일`) })).toBeEnabled();
  });

  it('프로그램 제목과 썸네일의 「?」 안내를 보인다', () => {
    render(<Harness initial={{ kind: 'CLUB' }} />);

    fireEvent.click(screen.getByRole('button', { name: /프로그램 제목.*(도움말|설명)/ }));
    expect(screen.getByText('다음 달 기수에도 그대로 쓰는 클럽 이름입니다. 연월은 빼 주세요.')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '썸네일 설명' }));
    expect(screen.getByText('비우면 카테고리에 맞는 기본 이미지가 쓰입니다.')).toBeInTheDocument();
    expect(screen.getByText('JPG · PNG · WEBP, 5MB 이하.')).toBeInTheDocument();
    expect(screen.getByText('카드에서는 가운데를 잘라 보여 주므로 정사각형을 권장합니다.')).toBeInTheDocument();
  });
});
