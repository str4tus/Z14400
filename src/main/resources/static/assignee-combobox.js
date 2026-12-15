export function createAssigneeCombobox(input, optionsList) {
  let members = [];
  let activeOptionIndex = -1;
  let isListDismissed = false;

  function getFilteredMembers() {
    const keyword = (input?.value ?? '').trim().toLowerCase();
    if (!keyword) return members;
    return members.filter((member) => member.username.toLowerCase().includes(keyword));
  }

  function updateActiveOption() {
    if (!optionsList || !input) return;
    const options = optionsList.querySelectorAll('.assignee-option');
    options.forEach((option, index) => {
      const isActive = index === activeOptionIndex;
      option.classList.toggle('is-active', isActive);
      option.setAttribute('aria-selected', isActive ? 'true' : 'false');
      if (isActive) {
        input.setAttribute('aria-activedescendant', option.id);
        option.scrollIntoView({ block: 'nearest' });
      }
    });
    if (activeOptionIndex < 0) {
      input.removeAttribute('aria-activedescendant');
    }
  }

  function close() {
    if (!optionsList || !input) return;
    optionsList.hidden = true;
    optionsList.replaceChildren();
    activeOptionIndex = -1;
    input.setAttribute('aria-expanded', 'false');
    input.removeAttribute('aria-activedescendant');
  }

  function select(username) {
    if (!input) return;
    isListDismissed = true;
    input.value = username;
    close();
  }

  function render() {
    if (!optionsList || !input) return;
    const candidates = getFilteredMembers();
    if (candidates.length === 0) {
      close();
      return;
    }

    optionsList.replaceChildren();
    candidates.forEach((member, index) => {
      const option = document.createElement('li');
      option.id = `assignee-option-${index}`;
      option.className = 'assignee-option';
      option.setAttribute('role', 'option');
      option.setAttribute('aria-selected', 'false');
      option.dataset.username = member.username;
      option.textContent = member.admin ? `${member.username} (管理者)` : member.username;
      option.addEventListener('mousedown', (event) => {
        event.preventDefault();
        select(member.username);
      });
      optionsList.append(option);
    });

    if (activeOptionIndex >= candidates.length) {
      activeOptionIndex = candidates.length - 1;
    }
    optionsList.hidden = false;
    input.setAttribute('aria-expanded', 'true');
    updateActiveOption();
  }

  if (input && optionsList) {
    optionsList.addEventListener('mousedown', (event) => {
      event.preventDefault();
    });

    input.addEventListener('focus', () => {
      isListDismissed = false;
      activeOptionIndex = -1;
      render();
    });

    input.addEventListener('click', () => {
      isListDismissed = false;
      if (optionsList.hidden) {
        activeOptionIndex = -1;
        render();
      }
    });

    input.addEventListener('input', () => {
      isListDismissed = false;
      activeOptionIndex = -1;
      render();
    });

    input.addEventListener('blur', () => {
      isListDismissed = false;
      close();
    });

    input.addEventListener('keydown', (event) => {
      if (event.key === 'ArrowDown') {
        event.preventDefault();
        if (optionsList.hidden) {
          activeOptionIndex = -1;
          render();
        }
        const options = optionsList.querySelectorAll('.assignee-option');
        if (options.length > 0) {
          activeOptionIndex = (activeOptionIndex + 1) % options.length;
          updateActiveOption();
        }
        return;
      }
      if (event.key === 'ArrowUp') {
        event.preventDefault();
        if (optionsList.hidden) {
          activeOptionIndex = -1;
          render();
        }
        const options = optionsList.querySelectorAll('.assignee-option');
        if (options.length > 0) {
          activeOptionIndex = activeOptionIndex <= 0
            ? options.length - 1
            : activeOptionIndex - 1;
          updateActiveOption();
        }
        return;
      }
      if (event.key === 'Enter' && !optionsList.hidden && activeOptionIndex >= 0) {
        const option = optionsList.querySelectorAll('.assignee-option')[activeOptionIndex];
        if (option?.dataset.username) {
          event.preventDefault();
          select(option.dataset.username);
        }
        return;
      }
      if (event.key === 'Escape' && !optionsList.hidden) {
        event.preventDefault();
        isListDismissed = true;
        close();
      }
    });
  }

  return {
    close,
    setMembers(nextMembers) {
      members = Array.isArray(nextMembers) ? nextMembers : [];
      if (optionsList && input && document.activeElement === input && !isListDismissed) {
        render();
      }
    }
  };
}
